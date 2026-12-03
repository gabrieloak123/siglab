package br.ufrn.dimap.siglab.research;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ResearcherProfileRepository extends JpaRepository<ResearcherProfile, Long> {
    boolean existsByAuthorIdAndUserIdNot(String authorId, Long userId);
    boolean existsByOrcidAndUserIdNot(String orcid, Long userId);
    boolean existsByAuthorId(String authorId);
    boolean existsByOrcid(String orcid);
}
