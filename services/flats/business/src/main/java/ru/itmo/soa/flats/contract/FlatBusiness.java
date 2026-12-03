package ru.itmo.soa.flats.contract;

import ru.itmo.soa.flats.dto.FlatPage;
import ru.itmo.soa.flats.model.*;
import ru.itmo.soa.flats.service.FlatFilter;

@jakarta.ejb.Remote
public interface FlatBusiness {
    FlatPage findPage(
            FlatFilter filter, java.util.List<String> order, int pageNumber, int pageSize);

    Flat findById(long id);

    Flat create(FlatRequest input);

    Flat replace(long id, FlatRequest input);

    Flat patch(long id, FlatRequest input);

    void delete(long id);

    long deleteByTransport(Transport transport);

    double averageNumberOfRooms();

    long countByHouseGreaterThan(HouseParams house);
}
