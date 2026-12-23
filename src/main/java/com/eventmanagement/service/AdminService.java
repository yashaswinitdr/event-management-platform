package com.eventmanagement.service;

import com.eventmanagement.dto.response.EventSalesResponse;
import com.eventmanagement.dto.response.PageResponse;
import com.eventmanagement.dto.response.UserResponse;
import com.eventmanagement.entity.User;
import com.eventmanagement.repository.EventRepository;
import com.eventmanagement.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AdminService {

    private final EventRepository eventRepository;
    private final UserRepository userRepository;

    public AdminService(EventRepository eventRepository, UserRepository userRepository) {
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
    }

    public PageResponse<EventSalesResponse> getEventSales(int page, int size) {
        return PageResponse.of(eventRepository.findSales(PageRequest.of(page, size)));
    }

    /** @param role only users with this role, or null for everyone */
    public PageResponse<UserResponse> getUsers(User.Role role, int page, int size) {
        PageRequest newestFirst = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        Page<User> users = role != null
                ? userRepository.findByRole(role, newestFirst)
                : userRepository.findAll(newestFirst);
        return PageResponse.of(users.map(UserResponse::of));
    }
}
