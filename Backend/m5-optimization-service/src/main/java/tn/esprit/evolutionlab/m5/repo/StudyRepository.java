package tn.esprit.evolutionlab.m5.repo;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.evolutionlab.m5.domain.Enums.StudyStatus;
import tn.esprit.evolutionlab.m5.domain.Study;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StudyRepository extends JpaRepository<Study, Long>, JpaSpecificationExecutor<Study> {

    long countByStatus(StudyStatus status);

    List<Study> findByStatusOrderByIdAsc(StudyStatus status);

    boolean existsByOwnerIdAndAgentIdAndStatusIn(String ownerId, Long agentId, Collection<StudyStatus> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Study s where s.id = :id")
    Optional<Study> lockById(@Param("id") Long id);

    /** Verrou : une seule instance de M5 passe l'étude de PENDING à RUNNING. */
    @Transactional @Modifying
    @Query("update Study s set s.status = 'RUNNING', s.startedAt = coalesce(s.startedAt, :now) where s.id = :id and s.status = 'PENDING'")
    int claim(@Param("id") Long id, @Param("now") Instant now);

    /** Changement de statut atomique (refusé si l'étude n'est plus dans un des statuts attendus). */
    @Transactional @Modifying
    @Query("update Study s set s.status = :to, s.finishedAt = :now, s.stopReason = :reason, s.failureReason = :failure "
            + "where s.id = :id and s.status in :from")
    int transition(@Param("id") Long id, @Param("from") Collection<StudyStatus> from, @Param("to") StudyStatus to,
                   @Param("reason") String reason, @Param("failure") String failure, @Param("now") Instant now);

    @Transactional @Modifying
    @Query("update Study s set s.status = 'PENDING', s.failureReason = null, s.finishedAt = null, s.stopReason = null, s.phase = 'SEARCH', s.startedAt = null "
            + "where s.id = :id and s.status = 'FAILED'")
    int restart(@Param("id") Long id);

    @Transactional @Modifying
    @Query("update Study s set s.convergenceJson = :c, s.totalTokens = :t where s.id = :id")
    int updateProgress(@Param("id") Long id, @Param("c") String convergenceJson, @Param("t") long totalTokens);

    @Transactional @Modifying
    @Query("update Study s set s.phase = :phase where s.id = :id")
    int updatePhase(@Param("id") Long id, @Param("phase") String phase);

    @Transactional @Modifying
    @Query("update Study s set s.name = :name where s.id = :id")
    int updateName(@Param("id") Long id, @Param("name") String name);

    @Transactional @Modifying
    @Query("update Study s set s.lastApplyError = :err where s.id = :id")
    int updateApplyError(@Param("id") Long id, @Param("err") String err);
}
