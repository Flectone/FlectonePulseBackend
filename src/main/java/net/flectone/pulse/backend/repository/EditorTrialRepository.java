package net.flectone.pulse.backend.repository;

import net.flectone.pulse.backend.model.EditorTrial;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EditorTrialRepository extends JpaRepository<EditorTrial, Long> {

    Optional<EditorTrial> findByServerUuid(String serverUuid);

    long countByFirstIp(String firstIp);

    List<EditorTrial> findAllByOrderByIdDesc();

}
