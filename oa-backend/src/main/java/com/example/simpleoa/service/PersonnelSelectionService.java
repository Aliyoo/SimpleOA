package com.example.simpleoa.service;

import com.example.simpleoa.dto.PersonnelFilterDTO;
import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.User;

import java.util.List;

/**
 * 人员选择服务接口
 * 提供人员筛选、搜索等功能
 * 
 * Requirements: 4.1, 4.3, 4.5, 5.1, 5.2, 5.3, 5.4, 5.5
 */
public interface PersonnelSelectionService {

    /**
     * 获取可分配人员列表（默认只返回ACTIVE和PROBATION状态）
     * Requirements: 4.1
     * 
     * @return 可分配的用户列表
     */
    List<User> getAssignableUsers();

    /**
     * 获取可分配人员列表（支持自定义状态过滤）
     * Requirements: 4.5
     * 
     * @param includeStatuses 要包含的状态列表
     * @return 符合状态条件的用户列表
     */
    List<User> getAssignableUsers(List<PersonnelStatus> includeStatuses);

    /**
     * 按条件筛选人员
     * Requirements: 5.1, 5.2, 5.3, 5.4, 5.5
     * 
     * @param filter 筛选条件
     * @return 符合条件的用户列表
     */
    List<User> filterUsers(PersonnelFilterDTO filter);

    /**
     * 搜索人员（支持姓名、工号、部门）
     * Requirements: 4.3
     * 
     * @param keyword 搜索关键字
     * @param includeStatuses 要包含的状态列表，为null时使用默认状态
     * @return 匹配的用户列表
     */
    List<User> searchUsers(String keyword, List<PersonnelStatus> includeStatuses);
}
