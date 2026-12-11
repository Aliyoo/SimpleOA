package com.example.simpleoa.repository;

import com.example.simpleoa.model.ReimbursementItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReimbursementItemRepository extends JpaRepository<ReimbursementItem, Long> {

    /**
     * 批量取费用明细的类别信息（requestId + itemId + itemCategory 标量投影），
     * 用于用户维度统计按"首条明细类别"分组，避免逐条懒加载（N+1）。
     */
    @Query("SELECT i.reimbursementRequest.id AS requestId, i.id AS itemId, i.itemCategory AS itemCategory " +
           "FROM ReimbursementItem i WHERE i.reimbursementRequest.id IN :requestIds")
    List<ItemCategoryProjection> findCategoryProjectionByRequestIds(@Param("requestIds") List<Long> requestIds);

    interface ItemCategoryProjection {
        Long getRequestId();
        Long getItemId();
        String getItemCategory();
    }
}
