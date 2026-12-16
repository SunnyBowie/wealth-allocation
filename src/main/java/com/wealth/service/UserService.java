package com.wealth.service;

import com.wealth.dto.LoginDTO;
import com.wealth.dto.RegisterDTO;
import com.wealth.entity.User;

/**
 * 用户服务
 */
public interface UserService {

    User register(RegisterDTO dto);

    User login(LoginDTO dto);

    User getUserById(Long id);
}
