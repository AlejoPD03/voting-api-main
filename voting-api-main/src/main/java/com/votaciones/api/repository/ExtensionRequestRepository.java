package com.votaciones.api.repository;

import com.votaciones.api.model.ExtensionRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExtensionRequestRepository extends JpaRepository<ExtensionRequest, String> {

    List<ExtensionRequest> findByElectionIdAndStatus(String electionId, String status);

    List<ExtensionRequest> findTop20ByOrderByCreatedAtDesc();
}