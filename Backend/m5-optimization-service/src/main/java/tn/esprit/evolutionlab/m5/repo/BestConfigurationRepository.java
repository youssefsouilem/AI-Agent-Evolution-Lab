package tn.esprit.evolutionlab.m5.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.evolutionlab.m5.domain.BestConfiguration;

public interface BestConfigurationRepository extends JpaRepository<BestConfiguration, Long> {
    @Transactional
    void deleteByStudyId(Long studyId);
}
