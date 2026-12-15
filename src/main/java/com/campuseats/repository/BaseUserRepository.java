package com.campuseats.repository;

import com.campuseats.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Base repository for {@link User}. Kept free of extra imports/type arguments
 * beyond {@code JpaRepository<User, Long>} to work around a javac 25
 * classpath-lookup quirk that fails to resolve {@code JpaRepository} when a
 * compilation unit combines it with additional imports.
 */
public interface BaseUserRepository extends JpaRepository<User, Long> {
}
