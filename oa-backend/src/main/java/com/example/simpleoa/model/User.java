package com.example.simpleoa.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.persistence.*;
import lombok.Data;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Entity
@Table(name = "`user`")
@Data
public class User implements UserDetails {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false)
    private String realName;

    @Column(nullable = false)
    @JsonIgnore
    private String password;

    @Column(nullable = false, unique = true)
    private String email;

    private String phoneNumber;

    @Column(nullable = false)
    @JsonProperty("enabled")
    private Integer enabled = 1;

    @JsonTypeInfo(use = JsonTypeInfo.Id.NONE)
    @JsonDeserialize(as = java.util.ArrayList.class)
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
        name = "role_user",
        joinColumns = @JoinColumn(name = "user_id"),
        inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    private List<Role> roles;

    @ManyToOne
    @JoinColumn(name = "position_id")
    @JsonIgnore // 添加JsonIgnore避免循环引用
    private Position position;

    @Column
    private String department;

    @Column
    private String employeeNumber;

    @Column
    @Temporal(TemporalType.DATE)
    private Date hireDate;

    /**
     * 人员状态，默认为在职(ACTIVE)
     * 保持与enabled字段的向后兼容
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "personnel_status")
    private PersonnelStatus personnelStatus = PersonnelStatus.ACTIVE;

    /**
     * 离职日期
     */
    @Column(name = "resignation_date")
    @Temporal(TemporalType.DATE)
    private Date resignationDate;

    /**
     * 离职原因
     */
    @Column(name = "resignation_reason", length = 500)
    private String resignationReason;

    @Override
    @JsonIgnore
    public Collection<? extends GrantedAuthority> getAuthorities() {
        Set<GrantedAuthority> authorities = new HashSet<>();
        if (roles == null) {
            return authorities;
        }
        for (Role role : roles) {
            if (role == null) continue;
            String roleName = role.getName();
            if (roleName != null) {
                authorities.add(new SimpleGrantedAuthority(
                    roleName.startsWith("ROLE_") ? roleName : "ROLE_" + roleName));
            }
            if (role.getPermissions() != null) {
                role.getPermissions().stream()
                    .filter(permission -> permission != null && permission.getName() != null)
                    .map(permission -> new SimpleGrantedAuthority(permission.getName()))
                    .forEach(authorities::add);
            }
        }
        return authorities;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    @JsonIgnore
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    @JsonIgnore
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    @JsonIgnore
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    @JsonIgnore
    public boolean isEnabled() {
        return enabled == 1;
    }
    
    // 显式提供enabled字段的getter
    public Integer getEnabled() {
        return enabled;
    }
    
    // 显式提供enabled字段的setter
    public void setEnabled(Integer enabled) {
        this.enabled = enabled;
    }
}
