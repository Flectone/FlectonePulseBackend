package net.flectone.pulse.backend.service;

import com.maxmind.db.CHMCache;
import com.maxmind.db.MaxMindDbConstructor;
import com.maxmind.db.MaxMindDbParameter;
import com.maxmind.db.Reader;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

@Slf4j
@Service
public class GeoIpService {

    private static final String UNKNOWN = "Unknown";
    private static final String GITHUB_GEOLITE_URL = "https://github.com/P3TERX/GeoLite.mmdb/releases/latest/download/GeoLite2-Country.mmdb";
    private static final String JSDELIVR_GEOLITE_URL = "https://cdn.jsdelivr.net/gh/wp-statistics/GeoLite2-Country@master/GeoLite2-Country.mmdb.gz";
    private static final String DBIP_URL_TEMPLATE = "https://download.db-ip.com/free/dbip-country-lite-%s.mmdb.gz";
    private static final DateTimeFormatter YEAR_MONTH_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final Duration MAX_DB_AGE = Duration.ofDays(30);
    private static final Pattern IP_LITERAL_PATTERN = Pattern.compile("^[0-9a-fA-F.:]+$");

    // Maps ISO 3166-1 alpha-2 codes whose English names in GeoLite2/DB-IP differ from ECharts world.json
    private static final Map<String, String> ISO_TO_MAP_NAME = Map.ofEntries(
            Map.entry("AG", "Antigua and Barb."),
            Map.entry("AX", "Aland"),
            Map.entry("BA", "Bosnia and Herz."),
            Map.entry("BN", "Brunei"),
            Map.entry("BO", "Bolivia"),
            Map.entry("BS", "Bahamas"),
            Map.entry("CD", "Dem. Rep. Congo"),
            Map.entry("CF", "Central African Rep."),
            Map.entry("CG", "Congo"),
            Map.entry("CI", "Côte d'Ivoire"),
            Map.entry("CV", "Cape Verde"),
            Map.entry("CW", "Curaçao"),
            Map.entry("CZ", "Czech Rep."),
            Map.entry("DO", "Dominican Rep."),
            Map.entry("EH", "W. Sahara"),
            Map.entry("FK", "Falkland Is."),
            Map.entry("FM", "Micronesia"),
            Map.entry("FO", "Faeroe Is."),
            Map.entry("GM", "Gambia"),
            Map.entry("GQ", "Eq. Guinea"),
            Map.entry("GS", "S. Geo. and S. Sandw. Is."),
            Map.entry("HM", "Heard I. and McDonald Is."),
            Map.entry("IO", "Br. Indian Ocean Ter."),
            Map.entry("IR", "Iran"),
            Map.entry("KP", "Dem. Rep. Korea"),
            Map.entry("KR", "Korea"),
            Map.entry("KY", "Cayman Is."),
            Map.entry("LA", "Lao PDR"),
            Map.entry("MD", "Moldova"),
            Map.entry("MK", "Macedonia"),
            Map.entry("MM", "Myanmar"),
            Map.entry("MP", "N. Mariana Is."),
            Map.entry("NL", "Netherlands"),
            Map.entry("PF", "Fr. Polynesia"),
            Map.entry("PM", "St. Pierre and Miquelon"),
            Map.entry("PS", "Palestine"),
            Map.entry("RU", "Russia"),
            Map.entry("SB", "Solomon Is."),
            Map.entry("SS", "S. Sudan"),
            Map.entry("ST", "São Tomé and Principe"),
            Map.entry("SY", "Syria"),
            Map.entry("SZ", "Swaziland"),
            Map.entry("TC", "Turks and Caicos Is."),
            Map.entry("TF", "Fr. S. Antarctic Lands"),
            Map.entry("TR", "Turkey"),
            Map.entry("TZ", "Tanzania"),
            Map.entry("US", "United States"),
            Map.entry("VC", "St. Vin. and Gren."),
            Map.entry("VE", "Venezuela"),
            Map.entry("VI", "U.S. Virgin Is."),
            Map.entry("VN", "Vietnam")
    );

    private final Path databasePath;
    private final boolean autoUpdate;
    private final HttpClient httpClient;
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private Reader reader;

    public GeoIpService(
            @Value("${geoip.database-path:./data/GeoLite2-Country.mmdb}") String databasePath,
            @Value("${geoip.auto-update:true}") boolean autoUpdate
    ) {
        this.databasePath = Path.of(databasePath);
        this.autoUpdate = autoUpdate;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    @PostConstruct
    public void init() {
        boolean loaded = loadFromDisk();

        if (!autoUpdate) {
            if (!loaded) {
                log.warn("GeoIP database not found at {} and auto-update is disabled", databasePath.toAbsolutePath());
            }
            return;
        }

        if (!loaded || isDatabaseStale()) {
            updateDatabase();
        }
    }

    @Scheduled(cron = "0 0 4 2 * *", zone = "UTC")
    public void scheduledUpdate() {
        if (autoUpdate) {
            updateDatabase();
        }
    }

    @PreDestroy
    public void destroy() {
        lock.writeLock().lock();
        try {
            closeQuietly(reader);
            reader = null;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public String lookupCountry(String rawIp) {
        String ip = sanitizeIp(rawIp);
        if (ip == null) {
            return UNKNOWN;
        }

        InetAddress address;
        try {
            address = InetAddress.getByName(ip);
        } catch (IOException e) {
            log.debug("Invalid IP address for GeoIP lookup: {}", rawIp);
            return UNKNOWN;
        }

        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isSiteLocalAddress()
                || address.isLinkLocalAddress()) {
            return UNKNOWN;
        }

        lock.readLock().lock();
        try {
            if (reader == null) {
                return UNKNOWN;
            }

            GeoLookupRecord result = reader.get(address, GeoLookupRecord.class);
            if (result == null) {
                return UNKNOWN;
            }

            CountryRecord country = result.country() != null ? result.country() : result.registeredCountry();
            if (country == null) {
                return UNKNOWN;
            }

            if (country.isoCode() != null) {
                String mapped = ISO_TO_MAP_NAME.get(country.isoCode().toUpperCase());
                if (mapped != null) {
                    return mapped;
                }
            }

            if (country.names() != null) {
                String englishName = country.names().get("en");
                if (englishName != null && !englishName.isBlank()) {
                    return englishName;
                }
            }

            return UNKNOWN;
        } catch (IOException e) {
            log.warn("GeoIP lookup failed for IP {}: {}", ip, e.getMessage());
            return UNKNOWN;
        } finally {
            lock.readLock().unlock();
        }
    }

    public boolean updateDatabase() {
        YearMonth currentMonth = YearMonth.now(ZoneOffset.UTC);
        List<String> sources = List.of(
                GITHUB_GEOLITE_URL,
                JSDELIVR_GEOLITE_URL,
                DBIP_URL_TEMPLATE.formatted(currentMonth.format(YEAR_MONTH_FORMATTER)),
                DBIP_URL_TEMPLATE.formatted(currentMonth.minusMonths(1).format(YEAR_MONTH_FORMATTER))
        );

        for (String url : sources) {
            if (downloadAndInstall(url)) {
                return true;
            }
        }

        log.error("Failed to download GeoIP database from all configured sources");
        return false;
    }

    private boolean downloadAndInstall(String url) {
        Path tempFile = null;
        try {
            Path parent = databasePath.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }

            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(30))
                    .header("User-Agent", "FlectonePulseBackend")
                    .GET()
                    .build();

            log.info("Downloading GeoIP database from {}", url);
            HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());

            if (response.statusCode() != 200) {
                log.warn("GeoIP download from {} returned HTTP {}", url, response.statusCode());
                return false;
            }

            byte[] payload = response.body();
            if (payload == null || payload.length == 0) {
                log.warn("GeoIP download from {} returned empty body", url);
                return false;
            }

            tempFile = Files.createTempFile(parent, "geoip-", ".mmdb.tmp");
            if (url.endsWith(".gz")) {
                try (GZIPInputStream gzipStream = new GZIPInputStream(new ByteArrayInputStream(payload))) {
                    Files.copy(gzipStream, tempFile, StandardCopyOption.REPLACE_EXISTING);
                }
            } else {
                Files.write(tempFile, payload);
            }

            Reader newReader = new Reader(tempFile.toFile(), Reader.FileMode.MEMORY, new CHMCache());
            try {
                moveReplacing(tempFile, databasePath);
                tempFile = null;
            } catch (IOException e) {
                closeQuietly(newReader);
                throw e;
            }

            swapReader(newReader);
            log.info("GeoIP database updated successfully at {} ({} bytes)", databasePath.toAbsolutePath(), Files.size(databasePath));
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("GeoIP database download interrupted for {}", url);
            return false;
        } catch (IOException e) {
            log.warn("Failed to download or load GeoIP database from {}: {}", url, e.getMessage());
            return false;
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                }
            }
        }
    }

    private boolean loadFromDisk() {
        try {
            if (!Files.isRegularFile(databasePath) || Files.size(databasePath) == 0) {
                return false;
            }

            Reader diskReader = new Reader(databasePath.toFile(), Reader.FileMode.MEMORY, new CHMCache());
            swapReader(diskReader);
            log.info("Loaded GeoIP database from {}", databasePath.toAbsolutePath());
            return true;
        } catch (IOException e) {
            log.warn("Failed to load existing GeoIP database from {}: {}", databasePath.toAbsolutePath(), e.getMessage());
            return false;
        }
    }

    private boolean isDatabaseStale() {
        try {
            Instant lastModified = Files.getLastModifiedTime(databasePath).toInstant();
            return Duration.between(lastModified, Instant.now()).compareTo(MAX_DB_AGE) > 0;
        } catch (IOException e) {
            return true;
        }
    }

    private void swapReader(Reader newReader) {
        lock.writeLock().lock();
        try {
            Reader previous = this.reader;
            this.reader = newReader;
            closeQuietly(previous);
        } finally {
            lock.writeLock().unlock();
        }
    }

    private static void moveReplacing(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void closeQuietly(Reader reader) {
        if (reader != null) {
            try {
                reader.close();
            } catch (IOException ignored) {
            }
        }
    }

    static String sanitizeIp(String rawIp) {
        if (rawIp == null) {
            return null;
        }

        String ip = rawIp.trim();
        if (ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            return null;
        }

        if (ip.startsWith("[")) {
            int closingBracket = ip.indexOf(']');
            if (closingBracket <= 1) {
                return null;
            }
            ip = ip.substring(1, closingBracket);
        } else if (ip.contains(".") && ip.indexOf(':') == ip.lastIndexOf(':') && ip.contains(":")) {
            ip = ip.substring(0, ip.indexOf(':'));
        }

        int zoneIndex = ip.indexOf('%');
        if (zoneIndex > 0) {
            ip = ip.substring(0, zoneIndex);
        }

        if (!IP_LITERAL_PATTERN.matcher(ip).matches()) {
            return null;
        }

        return ip;
    }

    public record GeoLookupRecord(
            @MaxMindDbParameter(name = "country") CountryRecord country,
            @MaxMindDbParameter(name = "registered_country") CountryRecord registeredCountry
    ) {
        @MaxMindDbConstructor
        public GeoLookupRecord {
        }
    }

    public record CountryRecord(
            @MaxMindDbParameter(name = "iso_code") String isoCode,
            @MaxMindDbParameter(name = "names") Map<String, String> names
    ) {
        @MaxMindDbConstructor
        public CountryRecord {
        }
    }
}
