package net.flectone.pulse.backend.repository;

import net.flectone.pulse.backend.model.Addon;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AddonsRepository extends JpaRepository<Addon, Long> {

    List<Addon> findAllByOrderByIdDesc();

    Page<Addon> findAllByValidTrueOrderByIdAsc(Pageable pageable);

    @Query("SELECT a FROM Addon a WHERE a.valid = true ORDER BY function('RAND')")
    Page<Addon> findRandomValid(Pageable pageable);

    @Query("SELECT a FROM Addon a WHERE a.valid = true AND (" +
            "LOWER(a.name) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
            "LOWER(COALESCE(a.author, '')) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
            "LOWER(a.descriptionRu) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
            "LOWER(a.descriptionEn) LIKE LOWER(CONCAT('%', :search, '%'))" +
            ") ORDER BY a.id ASC")
    Page<Addon> searchValid(@Param("search") String search, Pageable pageable);

}
