package ru.itmo.soa.flats.service;

import ru.itmo.soa.flats.contract.*;
import ru.itmo.soa.flats.dto.FlatPage;
import ru.itmo.soa.flats.model.*;

@org.springframework.stereotype.Service
public class FlatService {
    private final FlatBusiness business;

    public FlatService(FlatBusiness business) {
        this.business = business;
    }

    public FlatPage findPage(
            FlatFilter filter, java.util.List<String> order, int pageNumber, int pageSize) {
        return business.findPage(filter, order, pageNumber, pageSize);
    }

    public Flat findById(long id) {
        return business.findById(id);
    }

    public Flat create(FlatRequest input) {
        return business.create(input);
    }

    public Flat replace(long id, FlatRequest input) {
        return business.replace(id, input);
    }

    public Flat patch(long id, FlatRequest input) {
        return business.patch(id, input);
    }

    public void delete(long id) {
        business.delete(id);
    }

    public long deleteByTransport(Transport transport) {
        return business.deleteByTransport(transport);
    }

    public double averageNumberOfRooms() {
        return business.averageNumberOfRooms();
    }

    public long countByHouseGreaterThan(HouseParams house) {
        return business.countByHouseGreaterThan(house);
    }
}
