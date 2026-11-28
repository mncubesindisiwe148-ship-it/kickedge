package com.kickedge.service;

import com.kickedge.domain.AppUser;
import com.kickedge.repo.UserRepository;
import com.kickedge.web.ApiException;
import com.kickedge.web.Dto;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {

    private final UserRepository users;

    public AdminService(UserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<Dto.AdminUserView> listUsers() {
        return users.findAll().stream().map(this::view).toList();
    }

    @Transactional
    public Dto.AdminUserView update(long id, Dto.UpdateUserRequest r) {
        AppUser u = users.findById(id).orElseThrow(() -> ApiException.notFound("User not found"));
        if (r.plan() != null) {
            u.setPlan(r.plan());
        }
        if (r.enabled() != null) {
            u.setEnabled(r.enabled());
        }
        return view(users.save(u));
    }

    private Dto.AdminUserView view(AppUser u) {
        return new Dto.AdminUserView(u.getId(), u.getEmail(), u.getDisplayName(), u.getRole().name(),
                u.getPlan().name(), u.isEnabled(), u.getCreatedAt());
    }
}
