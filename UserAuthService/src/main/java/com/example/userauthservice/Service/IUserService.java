package com.example.userauthservice.Service;


import com.example.userauthservice.DTO.UserRequestDTO;
import com.example.userauthservice.Model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface IUserService {
    User createUser(UserRequestDTO userRequestDTO);

    User getUserById(Long id);

    List<User> getAllUsers();
    Page<User> getAllUsers(Pageable pageable);
    User updateUser(Long id, UserRequestDTO userRequestDTO);

    boolean deleteUser(Long id);
}
