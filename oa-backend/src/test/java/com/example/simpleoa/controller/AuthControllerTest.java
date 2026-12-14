package com.example.simpleoa.controller;

import com.example.simpleoa.config.TestSecurityConfig;
import com.example.simpleoa.model.Permission;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.security.JwtTokenProvider;
import com.example.simpleoa.service.PermissionService;
import com.example.simpleoa.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Set;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import(TestSecurityConfig.class)
@ActiveProfiles("test")
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UserService userService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private PermissionService permissionService;

    @MockBean
    private PasswordEncoder passwordEncoder;

    @Test
    void getCurrentUser_shouldRefreshUserAndSerializeWithoutLazyMaps() throws Exception {
        Permission perm = new Permission();
        perm.setId(7L);
        perm.setName("balance:view");
        perm.setPermissionType("FUNCTIONAL");
        perm.setIsActive(true);

        Role role = new Role();
        role.setId(4L);
        role.setName("ROLE_USER");
        role.setPermissions(Set.of(perm));

        User principal = new User();
        principal.setId(4L);
        principal.setUsername("emp1");
        principal.setRealName("旧名称");
        principal.setEmail("emp1@example.com");
        principal.setRoles(List.of(role));

        User freshUser = new User();
        freshUser.setId(4L);
        freshUser.setUsername("emp1");
        freshUser.setRealName("普通员工");
        freshUser.setEmail("emp1@example.com");
        freshUser.setRoles(List.of(role));

        when(userService.getUserById(4L)).thenReturn(freshUser);

        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        mockMvc.perform(get("/api/auth/me").with(authentication(auth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("emp1"))
                .andExpect(jsonPath("$.realName").value("普通员工"))
                .andExpect(jsonPath("$.roles[0].permissions[0].functionPermissions").doesNotExist())
                .andExpect(jsonPath("$.roles[0].permissions[0].dataPermissions").doesNotExist());
    }
}
