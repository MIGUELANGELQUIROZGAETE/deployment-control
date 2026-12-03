package com.deploymentcontrol.service;

import com.deploymentcontrol.dto.response.UserResponse;
import com.deploymentcontrol.entity.User;
import com.deploymentcontrol.mapper.UserMapper;
import com.deploymentcontrol.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminServiceImpl implements AdminService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> findAllUsers() {
        return userRepository.findAll().stream().map(userMapper::toUserResponse).toList();
    }

    @Override
    @Transactional
    public UserResponse promoteToAdmin(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("User not found with id: " + id));
        user.setRole(User.ROLE_ADMIN);
        log.info("User id={} promoted to ADMIN", id);
        return userMapper.toUserResponse(userRepository.save(user));
    }
}
