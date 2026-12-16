package net.flectone.pulse.backend.repository;

import net.flectone.pulse.backend.model.Addon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AddonsRepository extends JpaRepository<Addon, Long> {

    List<Addon> findAllByOrderByIdAsc();

}
