package com.pdl.reportlayer.service;

import com.pdl.reportlayer.exception.BusinessException;
import com.pdl.reportlayer.logging.StructuredLogger;
import com.pdl.reportlayer.model.BaseEntity;
import com.pdl.reportlayer.repository.BaseRepository;
import lombok.Getter;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;

import java.io.Serializable;
import java.util.List;
import java.util.Optional;

@Getter
@Transactional(readOnly = true)
public abstract class BaseServiceImpl<T extends BaseEntity, ID extends Serializable> implements BaseService<T, ID> {
    
    protected final StructuredLogger log = StructuredLogger.getLogger(this.getClass());
    protected final BaseRepository<T, ID> repository;
    protected final String entityName;
    
    protected BaseServiceImpl(BaseRepository<T, ID> repository, String entityName) {
        this.repository = repository;
        this.entityName = entityName;
    }
    
    @Override
    @Transactional
    @CacheEvict(value = {"entities", "entity"}, allEntries = true)
    public T create(T entity) {
        validateEntity(entity);
        
        log.withEvent("entity_create")
            .with("entity", entityName)
            .info("Creating new entity");
        
        T savedEntity = repository.save(entity);
        
        log.withEvent("entity_created")
            .with("entity", entityName)
            .with("id", savedEntity.getId())
            .info("Entity created successfully");
        
        return savedEntity;
    }
    
    @Override
    @Transactional
    @CacheEvict(value = {"entities", "entity"}, allEntries = true)
    public T update(ID id, T entity) {
        T existingEntity = getById(id);
        
        validateEntity(entity);
        entity.setId(existingEntity.getId());
        entity.setCreatedAt(existingEntity.getCreatedAt());
        entity.setCreatedBy(existingEntity.getCreatedBy());
        entity.setVersion(existingEntity.getVersion());
        
        log.withEvent("entity_update")
            .with("entity", entityName)
            .with("id", id)
            .info("Updating entity");
        
        T updatedEntity = repository.save(entity);
        
        log.withEvent("entity_updated")
            .with("entity", entityName)
            .with("id", id)
            .info("Entity updated successfully");
        
        return updatedEntity;
    }
    
    @Override
    @Cacheable(value = "entity", key = "#id")
    public Optional<T> findById(ID id) {
        return repository.findByIdAndNotDeleted(id);
    }
    
    @Override
    public T getById(ID id) {
        return findById(id)
            .orElseThrow(() -> BusinessException.notFound(entityName, id));
    }
    
    @Override
    @Cacheable(value = "entities")
    public List<T> findAll() {
        return repository.findAllNotDeleted();
    }
    
    @Override
    @Cacheable(value = "entities")
    public Page<T> findAll(Pageable pageable) {
        return repository.findAllNotDeleted(pageable);
    }
    
    @Override
    @Cacheable(value = "entities_active")
    public List<T> findAllActive() {
        return repository.findAllActive();
    }
    
    @Override
    @Cacheable(value = "entities_active")
    public Page<T> findAllActive(Pageable pageable) {
        return repository.findAllActive(pageable);
    }
    
    @Override
    public Page<T> search(Specification<T> spec, Pageable pageable) {
        Specification<T> notDeleted = (root, query, cb) -> cb.equal(root.get("deleted"), false);
        return repository.findAll(spec.and(notDeleted), pageable);
    }
    
    @Override
    @Transactional
    @CacheEvict(value = {"entities", "entity"}, allEntries = true)
    public void deleteById(ID id) {
        if (!repository.existsById(id)) {
            throw BusinessException.notFound(entityName, id);
        }
        
        log.withEvent("entity_delete")
            .with("entity", entityName)
            .with("id", id)
            .info("Deleting entity");
        
        repository.deleteById(id);
        
        log.withEvent("entity_deleted")
            .with("entity", entityName)
            .with("id", id)
            .info("Entity deleted successfully");
    }
    
    @Override
    @Transactional
    @CacheEvict(value = {"entities", "entity"}, allEntries = true)
    public void deleteByIds(List<ID> ids) {
        log.withEvent("entities_delete")
            .with("entity", entityName)
            .with("count", ids.size())
            .info("Deleting multiple entities");
        
        repository.deleteAllById(ids);
    }
    
    @Override
    @Transactional
    @CacheEvict(value = {"entities", "entity"}, allEntries = true)
    public void softDeleteById(ID id) {
        if (!repository.existsById(id)) {
            throw BusinessException.notFound(entityName, id);
        }
        
        log.withEvent("entity_soft_delete")
            .with("entity", entityName)
            .with("id", id)
            .info("Soft deleting entity");
        
        repository.softDeleteById(id);
        
        log.withEvent("entity_soft_deleted")
            .with("entity", entityName)
            .with("id", id)
            .info("Entity soft deleted successfully");
    }
    
    @Override
    @Transactional
    @CacheEvict(value = {"entities", "entity"}, allEntries = true)
    public void softDeleteByIds(List<ID> ids) {
        log.withEvent("entities_soft_delete")
            .with("entity", entityName)
            .with("count", ids.size())
            .info("Soft deleting multiple entities");
        
        repository.softDeleteByIds(ids);
    }
    
    @Override
    @Transactional
    @CacheEvict(value = {"entities", "entity"}, allEntries = true)
    public void activate(ID id) {
        repository.updateActiveStatus(id, true);
        
        log.withEvent("entity_activated")
            .with("entity", entityName)
            .with("id", id)
            .info("Entity activated");
    }
    
    @Override
    @Transactional
    @CacheEvict(value = {"entities", "entity"}, allEntries = true)
    public void deactivate(ID id) {
        repository.updateActiveStatus(id, false);
        
        log.withEvent("entity_deactivated")
            .with("entity", entityName)
            .with("id", id)
            .info("Entity deactivated");
    }
    
    @Override
    public long count() {
        return repository.countNotDeleted();
    }
    
    @Override
    public long countActive() {
        return repository.countActive();
    }
    
    @Override
    public boolean existsById(ID id) {
        return repository.existsById(id);
    }
    
    @Override
    @Transactional
    @CacheEvict(value = {"entities", "entity"}, allEntries = true)
    public List<T> saveAll(List<T> entities) {
        entities.forEach(this::validateEntity);
        
        log.withEvent("entities_save")
            .with("entity", entityName)
            .with("count", entities.size())
            .info("Saving multiple entities");
        
        return repository.saveAll(entities);
    }
    
    @Override
    public void validateEntity(T entity) {
        // Override in subclasses for custom validation
        if (entity == null) {
            throw new IllegalArgumentException(entityName + " cannot be null");
        }
    }


}