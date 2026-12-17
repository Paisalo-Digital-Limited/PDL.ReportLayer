package com.pdl.reportlayer.repository;

import com.pdl.reportlayer.model.BaseEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

@NoRepositoryBean
public interface BaseRepository<T extends BaseEntity, ID> extends JpaRepository<T, ID>, JpaSpecificationExecutor<T> {

    @Query("SELECT e FROM #{#entityName} e WHERE e.deleted = false AND e.id = :id")
    Optional<T> findByIdAndNotDeleted(@Param("id") ID id);

    @Query("SELECT e FROM #{#entityName} e WHERE e.deleted = false")
    List<T> findAllNotDeleted();

    @Query("SELECT e FROM #{#entityName} e WHERE e.deleted = false")
    Page<T> findAllNotDeleted(Pageable pageable);

    @Query("SELECT e FROM #{#entityName} e WHERE e.active = true AND e.deleted = false")
    List<T> findAllActive();

    @Query("SELECT e FROM #{#entityName} e WHERE e.active = true AND e.deleted = false")
    Page<T> findAllActive(Pageable pageable);

    @Modifying
    @Query("UPDATE #{#entityName} e SET e.deleted = true, e.active = false WHERE e.id = :id")
    void softDeleteById(@Param("id") ID id);

    @Modifying
    @Query("UPDATE #{#entityName} e SET e.deleted = true, e.active = false WHERE e.id IN :ids")
    void softDeleteByIds(@Param("ids") List<ID> ids);

    @Modifying
    @Query("UPDATE #{#entityName} e SET e.active = :active WHERE e.id = :id")
    void updateActiveStatus(@Param("id") ID id, @Param("active") boolean active);

    @Query("SELECT COUNT(e) FROM #{#entityName} e WHERE e.deleted = false")
    long countNotDeleted();

    @Query("SELECT COUNT(e) FROM #{#entityName} e WHERE e.active = true AND e.deleted = false")
    long countActive();

    @Query("SELECT e FROM #{#entityName} e WHERE e.createdBy = :username AND e.deleted = false")
    List<T> findByCreatedBy(@Param("username") String username);

    @Query("SELECT e FROM #{#entityName} e WHERE e.createdAt >= :startDate AND e.createdAt <= :endDate AND e.deleted = false")
    List<T> findByDateRange(@Param("startDate") java.time.LocalDateTime startDate,
                            @Param("endDate") java.time.LocalDateTime endDate);
}