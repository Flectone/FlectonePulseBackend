package net.flectone.pulse.backend.repository;

import net.flectone.pulse.backend.dto.IntegerCount;
import net.flectone.pulse.backend.dto.LongCount;
import net.flectone.pulse.backend.dto.StringCount;
import net.flectone.pulse.backend.model.ServerMetrics;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface MetricsRepository extends JpaRepository<ServerMetrics, String> {

    @Query("SELECT " +
            "DATE_FORMAT(m.createdAt, '%Y-%m-%dT%H:00:00Z'), " +
            "COUNT(*) " +
            "FROM ServerMetrics m " +
            "WHERE m.createdAt >= :startTime AND m.createdAt <= :endTime " +
            "GROUP BY DATE_FORMAT(m.createdAt, '%Y-%m-%d %H:00:00') " +
            "ORDER BY DATE_FORMAT(m.createdAt, '%Y-%m-%d %H:00:00')")
    List<Object[]> countServersInRange(@Param("startTime") Instant startTime, @Param("endTime") Instant endTime);

    @Query("SELECT " +
            "DATE_FORMAT(m.createdAt, '%Y-%m-%dT%H:00:00Z'), " +
            "SUM(m.playerCount) " +
            "FROM ServerMetrics m " +
            "WHERE m.createdAt >= :startTime AND m.createdAt <= :endTime " +
            "GROUP BY DATE_FORMAT(m.createdAt, '%Y-%m-%d %H:00:00') " +
            "ORDER BY DATE_FORMAT(m.createdAt, '%Y-%m-%d %H:00:00')")
    List<Object[]> countPlayersInRange(@Param("startTime") Instant startTime, @Param("endTime") Instant endTime);

    @Query("SELECT NEW net.flectone.pulse.backend.dto.StringCount(" +
            "m.serverCore, " +
            "SUM(m.playerCount)) " +
            "FROM ServerMetrics m " +
            "WHERE m.createdAt >= :startTime " +
            "GROUP BY m.serverCore")
    List<StringCount> sumPlayersByServerCore(@Param("startTime") Instant startTime);

    @Query("SELECT NEW net.flectone.pulse.backend.dto.StringCount(m.serverCore, COUNT(m)) FROM ServerMetrics m WHERE m.createdAt >= :startTime GROUP BY m.serverCore")
    List<StringCount> countServerCoresAfter(@Param("startTime") Instant startTime);

    @Query("SELECT NEW net.flectone.pulse.backend.dto.StringCount(m.serverVersion, COUNT(m)) FROM ServerMetrics m WHERE m.createdAt >= :startTime GROUP BY m.serverVersion")
    List<StringCount> countServerVersionsAfter(@Param("startTime") Instant startTime);

    @Query("SELECT NEW net.flectone.pulse.backend.dto.StringCount(m.osName, COUNT(m)) FROM ServerMetrics m WHERE m.createdAt >= :startTime GROUP BY m.osName")
    List<StringCount> countOsNamesAfter(@Param("startTime") Instant startTime);

    @Query("SELECT NEW net.flectone.pulse.backend.dto.StringCount(m.osVersion, COUNT(m)) FROM ServerMetrics m WHERE m.createdAt >= :startTime GROUP BY m.osVersion")
    List<StringCount> countOsVersionsAfter(@Param("startTime") Instant startTime);

    @Query("SELECT NEW net.flectone.pulse.backend.dto.StringCount(m.osArchitecture, COUNT(m)) FROM ServerMetrics m WHERE m.createdAt >= :startTime GROUP BY m.osArchitecture")
    List<StringCount> countOsArchitecturesAfter(@Param("startTime") Instant startTime);

    @Query("SELECT NEW net.flectone.pulse.backend.dto.StringCount(m.javaVersion, COUNT(m)) FROM ServerMetrics m WHERE m.createdAt >= :startTime GROUP BY m.javaVersion")
    List<StringCount> countJavaVersionsAfter(@Param("startTime") Instant startTime);

    @Query("SELECT NEW net.flectone.pulse.backend.dto.IntegerCount(m.cpuCores, COUNT(m)) FROM ServerMetrics m WHERE m.createdAt >= :startTime GROUP BY m.cpuCores")
    List<IntegerCount> countCpuCoresAfter(@Param("startTime") Instant startTime);

    @Query("SELECT NEW net.flectone.pulse.backend.dto.LongCount(m.totalRAM, COUNT(m)) FROM ServerMetrics m WHERE m.createdAt >= :startTime GROUP BY m.totalRAM")
    List<LongCount> countTotalRamAfter(@Param("startTime") Instant startTime);

    @Query("SELECT NEW net.flectone.pulse.backend.dto.StringCount(m.location, COUNT(m)) FROM ServerMetrics m WHERE m.createdAt >= :startTime GROUP BY m.location")
    List<StringCount> countLocationsAfter(@Param("startTime") Instant startTime);

    @Query("SELECT NEW net.flectone.pulse.backend.dto.StringCount(m.projectVersion, COUNT(m)) FROM ServerMetrics m WHERE m.createdAt >= :startTime GROUP BY m.projectVersion")
    List<StringCount> countProjectVersionsAfter(@Param("startTime") Instant startTime);

    @Query("SELECT NEW net.flectone.pulse.backend.dto.StringCount(m.projectLanguage, COUNT(m)) FROM ServerMetrics m WHERE m.createdAt >= :startTime GROUP BY m.projectLanguage")
    List<StringCount> countProjectLanguagesAfter(@Param("startTime") Instant startTime);

    @Query("SELECT NEW net.flectone.pulse.backend.dto.StringCount(m.onlineMode, COUNT(m)) FROM ServerMetrics m WHERE m.createdAt >= :startTime GROUP BY m.onlineMode")
    List<StringCount> countOnlineModesAfter(@Param("startTime") Instant startTime);

    @Query("SELECT NEW net.flectone.pulse.backend.dto.StringCount(m.proxyMode, COUNT(m)) FROM ServerMetrics m WHERE m.createdAt >= :startTime GROUP BY m.proxyMode")
    List<StringCount> countProxyModesAfter(@Param("startTime") Instant startTime);

    @Query("SELECT NEW net.flectone.pulse.backend.dto.StringCount(m.databaseMode, COUNT(m)) FROM ServerMetrics m WHERE m.createdAt >= :startTime GROUP BY m.databaseMode")
    List<StringCount> countDatabaseModesAfter(@Param("startTime") Instant startTime);

    @Query("SELECT NEW net.flectone.pulse.backend.dto.StringCount(m.playerCount, COUNT(m)) FROM ServerMetrics m WHERE m.createdAt >= :startTime GROUP BY m.playerCount")
    List<IntegerCount> countPlayerAfter(@Param("startTime") Instant startTime);

    @Query("SELECT m.modules FROM ServerMetrics m WHERE m.createdAt >= :startTime")
    List<String> countModulesAfter(@Param("startTime") Instant startTime);

}