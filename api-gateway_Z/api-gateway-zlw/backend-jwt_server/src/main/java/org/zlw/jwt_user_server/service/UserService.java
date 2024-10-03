package org.zlw.jwt_user_server.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.zlw.jwt_user_server.dao.UserDao;
import org.zlw.jwt_user_server.model.User;

//@Slf4j
@Service//
@RequiredArgsConstructor//构造器注入
public class UserService {
    private final UserDao userDao;
    public User getUser(long userId) {
        return userDao.findById(userId).get();
    }
    public User login(String phoneNumer, String code) {
        return userDao.findByPhoneNumber(phoneNumer)
                .orElseGet(() -> userDao
                        .save(User.builder()
                                .nickname(phoneNumer)
                                .phoneNumber(phoneNumer)
                                .build()));
    }
}
