package br.ufrn.dimap.siglab.research;

import br.ufrn.dimap.siglab.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ResearchMembershipRepository
        extends JpaRepository<ResearchMembership, ResearchMembershipId> {

    @Query("SELECT m.user FROM ResearchMembership m WHERE m.researchGroup.group_id = :groupId")
    List<User> findUsersByGroupId(@Param("groupId") String groupId);

    @Query("SELECT m FROM ResearchMembership m WHERE m.researchGroup.group_id = :groupId")
    List<ResearchMembership> findByGroupId(@Param("groupId") String groupId);

    @Query("SELECT m FROM ResearchMembership m WHERE m.user.id = :userId")
    List<ResearchMembership> findByUserId(@Param("userId") Long userId);

    @Query("""
            SELECT CASE WHEN COUNT(m) > 0 THEN true ELSE false END
            FROM ResearchMembership m
            WHERE m.user.id = :userId
              AND m.researchGroup.group_id = :groupId
            """)
    boolean existsMember(@Param("userId") Long userId, @Param("groupId") String groupId);
}
