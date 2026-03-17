package com.campus.trade.repository;

import com.campus.trade.model.UserInfo;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<UserInfo, Long> {

    Optional<UserInfo> findByUsername(String username);

    long countByUsername(String username);

    long countByRole(String role);

    List<UserInfo> findAllByOrderByRegisterTimeDesc();
}
