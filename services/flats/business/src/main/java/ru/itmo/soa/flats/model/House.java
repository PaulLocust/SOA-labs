package ru.itmo.soa.flats.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;

import java.util.Comparator;

@XmlRootElement(name = "house")
@XmlType(propOrder = {"name", "year", "numberOfFloors", "numberOfFlatsOnFloor", "numberOfLifts"})
public class House implements java.io.Serializable {

    public static final Comparator<House> ORDER =
            Comparator.comparing(House::getYear, Comparator.nullsFirst(Comparator.naturalOrder()))
                    .thenComparing(
                            House::getNumberOfFlatsOnFloor,
                            Comparator.nullsFirst(Comparator.naturalOrder()))
                    .thenComparingInt(House::getNumberOfLifts)
                    .thenComparing(
                            House::getNumberOfFloors,
                            Comparator.nullsFirst(Comparator.naturalOrder()))
                    .thenComparing(
                            House::getName, Comparator.nullsFirst(Comparator.naturalOrder()));

    @NotBlank(message = "must not be empty")
    private String name;

    @NotNull(message = "must be specified")
    @Positive(message = "must be greater than 0")
    private Long year;

    @Positive(message = "must be greater than 0")
    private Long numberOfFloors;

    @NotNull(message = "must be specified")
    @Positive(message = "must be greater than 0")
    private Long numberOfFlatsOnFloor;

    @Positive(message = "must be greater than 0")
    private int numberOfLifts;

    public House() {}

    public House(
            String name,
            Long year,
            Long numberOfFloors,
            Long numberOfFlatsOnFloor,
            int numberOfLifts) {
        this.name = name;
        this.year = year;
        this.numberOfFloors = numberOfFloors;
        this.numberOfFlatsOnFloor = numberOfFlatsOnFloor;
        this.numberOfLifts = numberOfLifts;
    }

    public House copy() {
        return new House(name, year, numberOfFloors, numberOfFlatsOnFloor, numberOfLifts);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Long getYear() {
        return year;
    }

    public void setYear(Long year) {
        this.year = year;
    }

    public Long getNumberOfFloors() {
        return numberOfFloors;
    }

    public void setNumberOfFloors(Long numberOfFloors) {
        this.numberOfFloors = numberOfFloors;
    }

    public Long getNumberOfFlatsOnFloor() {
        return numberOfFlatsOnFloor;
    }

    public void setNumberOfFlatsOnFloor(Long numberOfFlatsOnFloor) {
        this.numberOfFlatsOnFloor = numberOfFlatsOnFloor;
    }

    public int getNumberOfLifts() {
        return numberOfLifts;
    }

    public void setNumberOfLifts(int numberOfLifts) {
        this.numberOfLifts = numberOfLifts;
    }
}
