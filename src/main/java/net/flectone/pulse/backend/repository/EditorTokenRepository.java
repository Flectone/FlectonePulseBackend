package net.flectone.pulse.backend.repository;

import net.flectone.pulse.backend.model.EditorToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface EditorTokenRepository extends JpaRepository<EditorToken, Long> {

    Optional<EditorToken> findByTokenHash(String tokenHash);

    List<EditorToken> findAllByOrderByIdDesc();

    List<EditorToken> findAllByDiscordUserIdOrderByIdDesc(String discordUserId);

    @Modifying
    @Query("UPDATE EditorToken t SET t.valid = false WHERE t.valid = true AND t.expiresAt IS NOT NULL AND t.expiresAt <= :now")
    int expireOutdatedTokens(@Param("now") Instant now);

}
