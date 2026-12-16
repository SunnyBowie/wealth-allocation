package com.wealth.repository;

import com.wealth.entity.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {
    Optional<UserProfile> findFirstByUserIdOrderByCreateTimeDesc(Long userId);
    List<UserProfile> findByUserIdOrderByCreateTimeDesc(Long userId);
}
