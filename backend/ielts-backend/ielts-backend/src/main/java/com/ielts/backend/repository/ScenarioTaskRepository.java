package com.ielts.backend.repository;

import com.ielts.backend.entity.ScenarioTask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ScenarioTaskRepository extends JpaRepository<ScenarioTask, UUID> {

    List<ScenarioTask> findByScenarioIdOrderByOrderingAsc(UUID scenarioId);

    void deleteByScenarioId(UUID scenarioId);
}
