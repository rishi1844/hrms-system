package com.hrms_backend.Service;
import com.hrms_backend.Entity.User;
import com.hrms_backend.Repository.UserRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepo;

    public CustomUserDetailsService(UserRepository user) {
        this.userRepo = user;
    }

    @Override
    public UserDetails loadUserByUsername(String email){
        User user = userRepo.findByEmail(email).orElseThrow(()->
                new UsernameNotFoundException("User not found with username: " + email)
        );
        return org.springframework.security.core.userdetails.User
                .withUsername(user.getEmail())
                .password(user.getPasswordHash())
                .authorities(
                        List.of(
                                new SimpleGrantedAuthority(
                                        "ROLE_" + user.getRole().name()
                                )
                        )
                )
                .disabled(!Boolean.TRUE.equals(user.getEnabled()))
                .build();
    }
}
