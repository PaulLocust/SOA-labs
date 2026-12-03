package ru.itmo.soa.flats.contract;

import ru.itmo.soa.flats.exception.ApiException;
import ru.itmo.soa.flats.model.Coordinates;
import ru.itmo.soa.flats.model.Flat;
import ru.itmo.soa.flats.model.Furnish;
import ru.itmo.soa.flats.model.Transport;
import ru.itmo.soa.flats.model.View;

import java.util.ArrayList;
import java.util.List;

public record FlatRequest(
        String name,
        Double coordinatesX,
        Float coordinatesY,
        Long area,
        Long price,
        Boolean balcony,
        Long numberOfRooms,
        Furnish furnish,
        View view,
        Transport transport,
        String houseName,
        Long houseYear,
        Long houseNumberOfFloors,
        Long houseNumberOfFlatsOnFloor,
        Integer houseNumberOfLifts)
        implements java.io.Serializable {

    HouseParams house() {
        return new HouseParams(
                houseName,
                houseYear,
                houseNumberOfFloors,
                houseNumberOfFlatsOnFloor,
                houseNumberOfLifts);
    }

    public Flat toFlat() {
        List<String> missing = new ArrayList<>();
        addIfNull(missing, "name", name);
        addIfNull(missing, "coordinatesX", coordinatesX);
        addIfNull(missing, "coordinatesY", coordinatesY);
        addIfNull(missing, "area", area);
        addIfNull(missing, "price", price);
        addIfNull(missing, "balcony", balcony);
        addIfNull(missing, "numberOfRooms", numberOfRooms);
        addIfNull(missing, "transport", transport);
        if (!missing.isEmpty()) {
            throw ApiException.missingParameters(missing);
        }

        Flat flat = new Flat();
        flat.setName(name);
        flat.setCoordinates(new Coordinates(coordinatesX, coordinatesY));
        flat.setArea(area);
        flat.setPrice(price);
        flat.setBalcony(balcony);
        flat.setNumberOfRooms(numberOfRooms);
        flat.setFurnish(furnish);
        flat.setView(view);
        flat.setTransport(transport);
        flat.setHouse(house().toOptionalHouse());
        return flat;
    }

    public void applyTo(Flat flat) {
        HouseParams house = house();
        if (name == null
                && coordinatesX == null
                && coordinatesY == null
                && area == null
                && price == null
                && balcony == null
                && numberOfRooms == null
                && furnish == null
                && view == null
                && transport == null
                && house.isEmpty()) {
            throw ApiException.badRequest("At least one field parameter must be specified");
        }
        if (name != null) {
            flat.setName(name);
        }
        if (coordinatesX != null) {
            flat.getCoordinates().setX(coordinatesX);
        }
        if (coordinatesY != null) {
            flat.getCoordinates().setY(coordinatesY);
        }
        if (area != null) {
            flat.setArea(area);
        }
        if (price != null) {
            flat.setPrice(price);
        }
        if (balcony != null) {
            flat.setBalcony(balcony);
        }
        if (numberOfRooms != null) {
            flat.setNumberOfRooms(numberOfRooms);
        }
        if (furnish != null) {
            flat.setFurnish(furnish);
        }
        if (view != null) {
            flat.setView(view);
        }
        if (transport != null) {
            flat.setTransport(transport);
        }
        if (house.isEmpty()) {
            return;
        }
        if (flat.getHouse() != null) {
            house.applyTo(flat.getHouse());
        } else {
            // у квартиры ещё нет дома: добавить его можно только целиком
            flat.setHouse(house.toOptionalHouse());
        }
    }

    private static void addIfNull(List<String> missing, String name, Object value) {
        if (value == null) {
            missing.add(name);
        }
    }
}
