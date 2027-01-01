package com.webcrafters.confease_backend.service;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

public abstract class CrudServiceImpl<T, ID> implements CrudService<T, ID> {

    protected final JpaRepository<T, ID> repository;

    protected CrudServiceImpl(JpaRepository<T, ID> repository) {
        this.repository = repository;
    }

    // A ResponseStatusException, so controllers that don't catch it still answer 404 rather than 500
    private static ResponseStatusException notFound(Object id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found: " + id);
    }

    @Override
    public List<T> getAll() {
        return repository.findAll();
    }

    @Override
    public T getById(ID id) {
        return repository.findById(id)
                .orElseThrow(() -> notFound(id));
    }

    @Override
    public T create(T data) {
        return repository.save(data);
    }

    @Override
    public T update(ID id, T data) {
        if (!repository.existsById(id)) {
            throw notFound(id);
        }
        return repository.save(data);
    }

    @Override
    public void delete(ID id) {
        if (!repository.existsById(id)) {
            throw notFound(id);
        }
        repository.deleteById(id);
    }
}

