package net.flectone.pulse.backend.service;

import net.flectone.pulse.backend.util.HttpUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class GeoIpServiceTest {

    @Test
    void downloadsDatabaseAndResolvesRealCountries(@TempDir Path tempDir) {
        Path dbPath = tempDir.resolve("GeoLite2-Country.mmdb");
        GeoIpService service = new GeoIpService(dbPath.toString(), true);

        try {
            service.init();

            assertTrue(Files.isRegularFile(dbPath), "GeoIP database file should be downloaded");
            assertEquals("United States", service.lookupCountry("8.8.8.8"));
            assertEquals("United States", service.lookupCountry("2001:4860:4860::8888"));
            assertEquals("United States", service.lookupCountry(" 8.8.8.8:443 "));
            assertEquals("United States", service.lookupCountry("[2001:4860:4860::8888]:443"));
            assertEquals("Russia", service.lookupCountry("77.88.8.8"));
            assertEquals("Germany", service.lookupCountry("194.25.0.68"));
            assertEquals("Netherlands", service.lookupCountry("145.100.185.15"));

            assertEquals("Unknown", service.lookupCountry("127.0.0.1"));
            assertEquals("Unknown", service.lookupCountry("192.168.1.1"));
            assertEquals("Unknown", service.lookupCountry("10.0.0.1"));
            assertEquals("Unknown", service.lookupCountry("0.0.0.0"));
            assertEquals("Unknown", service.lookupCountry(""));
            assertEquals("Unknown", service.lookupCountry(null));
            assertEquals("Unknown", service.lookupCountry("invalid-host.example"));
        } finally {
            service.destroy();
        }

        // Verify offline reload from existing local .mmdb file
        GeoIpService offlineService = new GeoIpService(dbPath.toString(), false);
        try {
            offlineService.init();
            assertEquals("United States", offlineService.lookupCountry("8.8.8.8"));
            assertEquals("Russia", offlineService.lookupCountry("77.88.8.8"));
        } finally {
            offlineService.destroy();
        }
    }

    @Test
    void extractsAndTrimsClientIpFromHeaders(@TempDir Path tempDir) {
        GeoIpService geoIpService = new GeoIpService(tempDir.resolve("missing.mmdb").toString(), false);
        HttpUtils httpUtils = new HttpUtils(geoIpService);

        try {
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.addHeader("X-Forwarded-For", " 8.8.8.8 , 10.0.0.1");
            request.setRemoteAddr("127.0.0.1");
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

            assertEquals("8.8.8.8", httpUtils.getClientIpAddressIfServletRequestExist());

            MockHttpServletRequest cfRequest = new MockHttpServletRequest();
            cfRequest.addHeader("CF-Connecting-IP", " 77.88.8.8 ");
            cfRequest.addHeader("X-Forwarded-For", "1.1.1.1");
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(cfRequest));

            assertEquals("77.88.8.8", httpUtils.getClientIpAddressIfServletRequestExist());
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }
}
