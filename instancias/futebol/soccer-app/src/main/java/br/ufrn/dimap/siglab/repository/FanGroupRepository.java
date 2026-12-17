package br.ufrn.dimap.siglab.repository;

import br.ufrn.dimap.siglab.model.FanGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;

@Repository
public interface FanGroupRepository extends JpaRepository<FanGroup, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT g FROM FanGroup g WHERE g.group_id = :id")
    Optional<FanGroup> findForUpdate(@Param("id") String id);
}
