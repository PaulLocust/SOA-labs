package ru.itmo.soa.flats.service;

import jakarta.ejb.*;
import jakarta.inject.Inject;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import ru.itmo.soa.flats.contract.*;
import ru.itmo.soa.flats.dto.FlatPage;
import ru.itmo.soa.flats.exception.ApiException;
import ru.itmo.soa.flats.model.*;
import ru.itmo.soa.flats.model.Flat;
import ru.itmo.soa.flats.model.House;
import ru.itmo.soa.flats.model.Transport;
import ru.itmo.soa.flats.repository.FlatRepository;

import java.util.Date;
import java.util.List;
import java.util.Set;

@Stateless
@TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
public class FlatBean implements FlatBusiness {

    public static final int MAX_PAGE_SIZE = 200;

    @EJB FlatRepository repository;
    @Inject Validator validator;

    public FlatPage findPage(FlatFilter filter, List<String> order, int pageNumber, int pageSize) {
        if (pageNumber < 0) {
            throw ApiException.unprocessable("Parameter 'pageNumber' must not be negative");
        }
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw ApiException.unprocessable(
                    "Parameter 'pageSize' must be between 1 and " + MAX_PAGE_SIZE);
        }
        filter.validateRanges();

        List<Flat> matching =
                repository.findAll().stream().filter(filter).sorted(FlatSort.parse(order)).toList();
        int total = matching.size();
        int totalPages = (total + pageSize - 1) / pageSize;
        long from = (long) pageNumber * pageSize;
        List<Flat> items =
                from >= total
                        ? List.of()
                        : matching.subList((int) from, (int) Math.min(total, from + pageSize));
        return new FlatPage(pageNumber, pageSize, total, totalPages, items);
    }

    public Flat findById(long id) {
        return repository.findById(checkId(id)).orElseThrow(() -> notFound(id));
    }

    public Flat create(FlatRequest input) {
        Flat flat = input.toFlat();
        flat.setCreationDate(new Date());
        validate(flat);
        return repository.insert(flat);
    }

    public Flat replace(long id, FlatRequest input) {
        Flat flat = input.toFlat();
        checkId(id);
        return repository.mutate(
                id,
                existing -> {
                    flat.setId(existing.getId());
                    flat.setCreationDate(existing.getCreationDate());
                    validate(flat);
                    return flat;
                });
    }

    public Flat patch(long id, FlatRequest changes) {
        checkId(id);
        return repository.mutate(
                id,
                flat -> {
                    changes.applyTo(flat);
                    validate(flat);
                    return flat;
                });
    }

    public void delete(long id) {
        if (!repository.deleteById(checkId(id))) {
            throw notFound(id);
        }
    }

    public long deleteByTransport(Transport transport) {
        return repository.deleteIf(flat -> flat.getTransport() == transport);
    }

    public double averageNumberOfRooms() {
        return repository.findAll().stream().mapToLong(Flat::getNumberOfRooms).average().orElse(0);
    }

    public long countByHouseGreaterThan(HouseParams input) {
        House house = input.toHouse();
        validate(house);
        return repository.findAll().stream()
                .map(Flat::getHouse)
                .filter(h -> h != null && House.ORDER.compare(h, house) > 0)
                .count();
    }

    private <T> void validate(T object) {
        Set<ConstraintViolation<T>> violations = validator.validate(object);
        if (!violations.isEmpty()) {
            throw ApiException.unprocessable(
                    violations.stream()
                            .map(
                                    v ->
                                            "Field '"
                                                    + (object instanceof House ? "house." : "")
                                                    + v.getPropertyPath()
                                                    + "' "
                                                    + v.getMessage())
                            .sorted()
                            .collect(java.util.stream.Collectors.joining("; ")));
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
