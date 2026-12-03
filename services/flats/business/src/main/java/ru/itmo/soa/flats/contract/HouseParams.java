package ru.itmo.soa.flats.contract;

import ru.itmo.soa.flats.exception.ApiException;
import ru.itmo.soa.flats.model.House;

import java.util.ArrayList;
import java.util.List;

public record HouseParams(
        String houseName,
        Long houseYear,
        Long houseNumberOfFloors,
        Long houseNumberOfFlatsOnFloor,
        Integer houseNumberOfLifts)
        implements java.io.Serializable {

    boolean isEmpty() {
        return houseName == null
                && houseYear == null
                && houseNumberOfFloors == null
                && houseNumberOfFlatsOnFloor == null
                && houseNumberOfLifts == null;
    }

    public House toHouse() {
        List<String> missing = new ArrayList<>();
        if (houseName == null) {
            missing.add("houseName");
        }
        if (houseYear == null) {
            missing.add("houseYear");
        }
        if (houseNumberOfFlatsOnFloor == null) {
            missing.add("houseNumberOfFlatsOnFloor");
        }
        if (houseNumberOfLifts == null) {
            missing.add("houseNumberOfLifts");
        }
        if (!missing.isEmpty()) {
            throw ApiException.missingParameters(missing);
        }
        return new House(
                houseName,
                houseYear,
                houseNumberOfFloors,
                houseNumberOfFlatsOnFloor,
                houseNumberOfLifts);
    }

    House toOptionalHouse() {
        if (isEmpty()) {
            return null;
        }
        if (houseName == null
                || houseYear == null
                || houseNumberOfFlatsOnFloor == null
                || houseNumberOfLifts == null) {
            throw ApiException.badRequest(
                    "Parameters houseName, houseYear, houseNumberOfFlatsOnFloor "
                            + "and houseNumberOfLifts must be specified together");
        }
        return toHouse();
    }

    public void applyTo(House house) {
        if (houseName != null) {
            house.setName(houseName);
        }
        if (houseYear != null) {
            house.setYear(houseYear);
        }
        if (houseNumberOfFloors != null) {
            house.setNumberOfFloors(houseNumberOfFloors);
        }
        if (houseNumberOfFlatsOnFloor != null) {
            house.setNumberOfFlatsOnFloor(houseNumberOfFlatsOnFloor);
        }
        if (houseNumberOfLifts != null) {
            house.setNumberOfLifts(houseNumberOfLifts);
        }
    }
}
