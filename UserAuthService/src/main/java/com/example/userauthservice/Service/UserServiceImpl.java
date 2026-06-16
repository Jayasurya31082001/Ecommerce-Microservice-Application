package com.example.userauthservice.Service;


import com.example.userauthservice.DTO.UserRequestDTO;
import com.example.userauthservice.Exception.UserNotFoundException;
import com.example.userauthservice.Model.State;
import com.example.userauthservice.Model.User;
import com.example.userauthservice.Repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class UserServiceImpl implements IUserService {

    private final UserRepository repo;
    private final PasswordEncoder passwordEncoder; // recommended: wire BCryptPasswordEncoder or spring-security-crypto

    public UserServiceImpl(UserRepository repo, PasswordEncoder passwordEncoder) {
        this.repo = repo;
        this.passwordEncoder = passwordEncoder;
    }


    @Override
    public User createUser(UserRequestDTO userRequestDTO) {
        // Check if user with this email already exists
        Optional<User> existingUser = repo.findByEmail(userRequestDTO.getEmail());

        if (existingUser.isPresent()) {
            User user = existingUser.get();

            // If user is inactive, reactivate and update details
            if (user.getState() == State.INACTIVE) {
                user.setUsername(userRequestDTO.getUsername());
                user.setPassword(passwordEncoder.encode(userRequestDTO.getPassword()));
                user.setState(State.ACTIVE);
                return repo.save(user);
            }

            // If user is already active, throw exception
            throw new IllegalArgumentException("User with email: " + userRequestDTO.getEmail() + " already exists");
        }

        // Create new user if doesn't exist
        User u = new User();
        u.setUsername(userRequestDTO.getUsername());
        u.setEmail(userRequestDTO.getEmail());
        u.setPassword(passwordEncoder.encode(userRequestDTO.getPassword()));
        u.setState(State.ACTIVE);
        return repo.save(u);
    }

    @Override
    public User getUserById(Long id) {
        return repo.findById(id).orElseThrow(() -> new UserNotFoundException("User not found with id: " + id));
    }

    @Override
    public List<User> getAllUsers() {
        return repo.findAll();
    }

    @Override
    public Page<User> getAllUsers(Pageable pageable) {
        return repo.findAll(pageable);
    }
    @Override
    public User updateUser(Long id, UserRequestDTO userRequestDTO) {
        User existing = getUserById(id);
        existing.setUsername(userRequestDTO.getUsername());
        existing.setEmail(userRequestDTO.getEmail());
        if (userRequestDTO.getPassword() != null && !userRequestDTO.getPassword().isBlank()) {
            existing.setPassword(passwordEncoder.encode(userRequestDTO.getPassword()));
        }
        return repo.save(existing);
    }

    @Override
    public boolean deleteUser(Long id) {
        try {
            User existing = getUserById(id);
            existing.setState(State.INACTIVE);
            repo.save(existing);
            return true;
        } catch (UserNotFoundException ex) {
            return false;
        }
    }
}
