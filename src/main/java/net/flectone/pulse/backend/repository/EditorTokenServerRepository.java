package net.flectone.pulse.backend.repository;

import net.flectone.pulse.backend.model.EditorTokenServer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EditorTokenServerRepository extends JpaRepository<EditorTokenServer, Long> {

    Optional<EditorTokenServer> findByTokenIdAndServerUuid(Long tokenId, String serverUuid);

    long countByTokenId(Long tokenId);

    List<EditorTokenServer> findAllByTokenIdOrderByLastSeenAtDesc(Long tokenId);

}
