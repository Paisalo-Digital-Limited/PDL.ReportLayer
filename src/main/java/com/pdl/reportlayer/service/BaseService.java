package com.pdl.reportlayer.service;

import com.pdl.reportlayer.model.BaseEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Optional;

public interface BaseService<T extends BaseEntity, ID> {
    
    T create(T entity);
    
    T update(ID id, T entity);
    
    Optional<T> findById(ID id);
    
    T getById(ID id);
    
    List<T> findAll();
    
    Page<T> findAll(Pageable pageable);
    
    List<T> findAllActive();
    
    Page<T> findAllActive(Pageable pageable);
    
    Page<T> search(Specification<T> spec, Pageable pageable);
    
    void deleteById(ID id);
    
    void deleteByIds(List<ID> ids);
    
    void softDeleteById(ID id);
    
    void softDeleteByIds(List<ID> ids);
    
    void activate(ID id);
    
    void deactivate(ID id);
    
    long count();
    
    long countActive();
    
    boolean existsById(ID id);
    
    List<T> saveAll(List<T> entities);
    
    void validateEntity(T entity);
}