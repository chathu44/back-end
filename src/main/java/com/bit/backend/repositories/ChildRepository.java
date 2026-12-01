package com.bit.backend.repositories;

import com.bit.backend.entities.ChildEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChildRepository extends JpaRepository<ChildEntity, Long> {
    @Query(
            value = "SELECT COUNT(*) FROM child WHERE parent_id = :parentId",
            nativeQuery = true
    )
    long countChildrenByParentId(@Param("parentId") Long parentId);
}
