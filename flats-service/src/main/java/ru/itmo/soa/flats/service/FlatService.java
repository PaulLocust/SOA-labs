package ru.itmo.soa.flats.service;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;
import ru.itmo.soa.flats.dto.FlatPage;
import ru.itmo.soa.flats.exception.ApiException;
import ru.itmo.soa.flats.model.Flat;
import ru.itmo.soa.flats.model.House;
import ru.itmo.soa.flats.model.Transport;
import ru.itmo.soa.flats.repository.FlatRepository;

import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

@Service
public class FlatService {

    public static final int MAX_PAGE_SIZE = 200;

    private final FlatRepository repository;
    private final Validator validator;

    public FlatService(FlatRepository repository, Validator validator) {
        this.repository = repository;
        this.validator = validator;
    }

    public FlatPage findPage(FlatFilter filter, Comparator<Flat> order, int pageNumber, int pageSize) {
        if (pageNumber < 0) {
            throw ApiException.unprocessable("Parameter 'pageNumber' must not be negative");
        }
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw ApiException.unprocessable("Parameter 'pageSize' must be between 1 and " + MAX_PAGE_SIZE);
        }
        filter.validateRanges();

        List<Flat> matching = repository.findAll().stream().filter(filter).sorted(order).toList();
        int total = matching.size();
        int totalPages = (total + pageSize - 1) / pageSize;
        long from = (long) pageNumber * pageSize;
        List<Flat> items = from >= total
                ? List.of()
                : matching.subList((int) from, (int) Math.min(total, from + pageSize));
        return new FlatPage(pageNumber, pageSize, total, totalPages, items);
    }

    public Flat findById(long id) {
        return repository.findById(checkId(id)).orElseThrow(() -> notFound(id));
    }

    public Flat create(Flat flat) {
        flat.setCreationDate(new Date());
        validate(flat);
        return repository.insert(flat);
    }

    /** PUT: заменяет все поля, кроме id и creationDate. */
    public synchronized Flat replace(long id, Flat flat) {
        Flat existing = findById(id);
        flat.setId(existing.getId());
        flat.setCreationDate(existing.getCreationDate());
        validate(flat);
        repository.update(flat);
        return flat;
    }

    /** PATCH: изменения применяются к копии, в коллекцию она попадает только после проверки. */
    public synchronized Flat patch(long id, Consumer<Flat> changes) {
        Flat flat = findById(id);
        changes.accept(flat);
        validate(flat);
        repository.update(flat);
        return flat;
    }

    public synchronized void delete(long id) {
        if (!repository.deleteById(checkId(id))) {
            throw notFound(id);
        }
    }

    public synchronized long deleteByTransport(Transport transport) {
        return repository.deleteIf(flat -> flat.getTransport() == transport);
    }

    public double averageNumberOfRooms() {
        return repository.findAll().stream().mapToLong(Flat::getNumberOfRooms).average().orElse(0);
    }

    public long countByHouseGreaterThan(House house) {
        validate(house);
        return repository.findAll().stream()
                .map(Flat::getHouse)
                .filter(h -> h != null && House.ORDER.compare(h, house) > 0)
                .count();
    }

    private <T> void validate(T object) {
        Set<ConstraintViolation<T>> violations = validator.validate(object);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
    }

    private static long checkId(long id) {
        if (id < 1) {
            throw ApiException.unprocessable("Field 'id' must be greater than 0");
        }
        return id;
    }

    private static ApiException notFound(long id) {
        return ApiException.notFound("Flat with id " + id + " not found");
    }
}
