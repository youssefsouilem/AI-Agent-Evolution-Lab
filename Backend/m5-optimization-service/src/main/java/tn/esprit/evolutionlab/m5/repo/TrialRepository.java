package tn.esprit.evolutionlab.m5.repo;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.evolutionlab.m5.domain.Trial;

import java.util.Collection;
import java.util.List;

public interface TrialRepository extends JpaRepository<Trial, Long> {
    List<Trial> findByStudyIdOrderByNumberAsc(Long studyId);
    List<Trial> findByStudyIdIn(Collection<Long> studyIds);
    Page<Trial> findByStudyIdOrderByNumberDesc(Long studyId, Pageable pageable);

    @Transactional @Modifying
    @Query("update Trial t set t.status = 'FAILED' where t.studyId = :id and t.status = 'RUNNING'")
    int failRunning(@Param("id") Long studyId);

    @Transactional @Modifying
    @Query("update Trial t set t.status = 'FAILED' where t.status = 'RUNNING'")
    int failAllRunning();

    @Transactional
    void deleteByStudyId(Long studyId);
}
