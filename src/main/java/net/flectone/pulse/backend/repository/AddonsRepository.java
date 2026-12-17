package net.flectone.pulse.backend.repository;

import net.flectone.pulse.backend.model.Addon;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface AddonsRepository extends JpaRepository<Addon, Long> {

    Page<Addon> findAllByOrderByIdAsc(Pageable pageable);

    @Query("SELECT a FROM Addon a ORDER BY function('RAND')")
    Page<Addon> findRandom(Pageable pageable);

    @Query("SELECT a FROM Addon a WHERE " +
            "LOWER(a.name) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
            "LOWER(COALESCE(a.author, '')) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
            "LOWER(a.descriptionRu) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
            "LOWER(a.descriptionEn) LIKE LOWER(CONCAT('%', :search, '%')) " +
            "ORDER BY a.id ASC")
    Page<Addon> searchAll(@Param("search") String search, Pageable pageable);

}
