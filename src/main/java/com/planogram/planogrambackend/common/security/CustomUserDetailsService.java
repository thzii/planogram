package com.planogram.planogrambackend.common.security;

import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Collections;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String username)
            throws UsernameNotFoundException {

        User user = userRepository.findByUsernameBypassTenant(username)
                .orElseThrow(() ->
                        new UsernameNotFoundException(
                                "Khong tim thay user: " + username
                        )
                );

        if (Boolean.FALSE.equals(user.getIsActive())) {
            throw new UsernameNotFoundException(
                    "Tai khoan da bi vo hieu hoa: " + username
            );
        }

        return new org.springframework.security.core.userdetails.User(
                user.getUsername(),
                user.getPasswordHash(),
                Collections.singletonList(
                        new SimpleGrantedAuthority(
                                "ROLE_" + user.getRole()
                        )
                )
        );
    }
}