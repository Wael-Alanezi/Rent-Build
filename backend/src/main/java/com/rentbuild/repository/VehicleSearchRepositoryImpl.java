package com.rentbuild.repository;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.query.QueryUtils;

import com.rentbuild.entity.Vehicle;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;

public class VehicleSearchRepositoryImpl implements VehicleSearchRepository {

    private final EntityManager entityManager;

    public VehicleSearchRepositoryImpl(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public List<Vehicle> findPagePlusOne(Specification<Vehicle> spec, Pageable pageable) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Vehicle> query = cb.createQuery(Vehicle.class);
        Root<Vehicle> root = query.from(Vehicle.class);
        root.fetch("owner");
        query.select(root)
                .where(spec.toPredicate(root, query, cb))
                .orderBy(QueryUtils.toOrders(pageable.getSort(), root, cb));
        return entityManager.createQuery(query)
                .setFirstResult((int) pageable.getOffset())
                .setMaxResults(pageable.getPageSize() + 1)
                .getResultList();
    }

    @Override
    public long countUpTo(Specification<Vehicle> spec, int limit) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Long> query = cb.createQuery(Long.class);
        Root<Vehicle> root = query.from(Vehicle.class);
        query.select(root.get("id")).where(spec.toPredicate(root, query, cb));
        return entityManager.createQuery(query).setMaxResults(limit).getResultList().size();
    }
}
