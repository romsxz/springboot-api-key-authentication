package com.example.apikeyauth.repository;

import com.example.apikeyauth.model.ApiKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ApiKeyRepository extends JpaRepository<ApiKey, String> {

    Optional<ApiKey> findByKeyHash(String keyHash);

    Optional<ApiKey> findByName(String name);

    boolean existsByName(String name);

    List<ApiKey> findAllByOrderByCreatedAtDesc();
}
