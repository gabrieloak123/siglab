package br.ufrn.dimap.siglab.fan;

import br.ufrn.dimap.siglab.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface FanMembershipRepository extends JpaRepository<FanMembership, FanMembershipId> {
    List<FanMembership> findByIdUserId(Long userId);
    List<FanMembership> findByIdGroupId(String groupId);

    @Query("select m.user from FanMembership m where m.id.groupId = :groupId")
    List<User> findUsersByGroupId(String groupId);
}
