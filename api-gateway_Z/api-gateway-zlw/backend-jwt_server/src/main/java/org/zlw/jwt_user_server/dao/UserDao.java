package org.zlw.jwt_user_server.dao;

import org.springframework.data.repository.CrudRepository;
import org.zlw.jwt_user_server.model.User;

import java.util.Optional;

public interface UserDao extends CrudRepository<User, Long> {
    Optional<User> findByPhoneNumber(String phoneNumber);
}

