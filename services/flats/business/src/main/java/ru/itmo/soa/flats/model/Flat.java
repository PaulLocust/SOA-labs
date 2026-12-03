package ru.itmo.soa.flats.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;

import java.util.Date;

@XmlRootElement(name = "flat")
@XmlType(
        propOrder = {
            "id",
            "name",
            "coordinates",
            "creationDate",
            "area",
            "price",
            "balcony",
            "numberOfRooms",
            "furnish",
            "view",
            "transport",
            "house"
        })
public class Flat implements java.io.Serializable {

    private static final int MAX_AREA = 982;
    private static final String AREA_RANGE = "must be between 1 and " + MAX_AREA;

    @Positive(message = "must be greater than 0")
    private Long id;

    @NotBlank(message = "must not be empty")
    private String name;

    @NotNull(message = "must be specified")
    @Valid
    private Coordinates coordinates;

    @NotNull(message = "must be specified")
    private Date creationDate;

    @Min(value = 1, message = AREA_RANGE)
    @Max(value = MAX_AREA, message = AREA_RANGE)
    private long area;

    @Positive(message = "must be greater than 0")
    private long price;

    private boolean balcony;

    @Positive(message = "must be greater than 0")
    private long numberOfRooms;

    private Furnish furnish;

    private View view;

    @NotNull(message = "must be specified")
    private Transport transport;

    @Valid private House house;

    public Flat copy() {
        Flat copy = new Flat();
        copy.id = id;
        copy.name = name;
        copy.coordinates = coordinates == null ? null : coordinates.copy();
        copy.creationDate = creationDate == null ? null : new Date(creationDate.getTime());
        copy.area = area;
        copy.price = price;
        copy.balcony = balcony;
        copy.numberOfRooms = numberOfRooms;
        copy.furnish = furnish;
        copy.view = view;
        copy.transport = transport;
        copy.house = house == null ? null : house.copy();
        return copy;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Coordinates getCoordinates() {
        return coordinates;
    }

    public void setCoordinates(Coordinates coordinates) {
        this.coordinates = coordinates;
    }

    public Date getCreationDate() {
        return creationDate;
    }

    public void setCreationDate(Date creationDate) {
        this.creationDate = creationDate;
    }

    public long getArea() {
        return area;
    }

    public void setArea(long area) {
        this.area = area;
    }

    public long getPrice() {
        return price;
    }

    public void setPrice(long price) {
        this.price = price;
    }

    public boolean isBalcony() {
        return balcony;
    }

    public void setBalcony(boolean balcony) {
        this.balcony = balcony;
    }

    public long getNumberOfRooms() {
        return numberOfRooms;
    }

    public void setNumberOfRooms(long numberOfRooms) {
        this.numberOfRooms = numberOfRooms;
    }

    public Furnish getFurnish() {
        return furnish;
    }

    public void setFurnish(Furnish furnish) {
        this.furnish = furnish;
    }

    public View getView() {
        return view;
    }

    public void setView(View view) {
        this.view = view;
    }

    public Transport getTransport() {
        return transport;
    }

    public void setTransport(Transport transport) {
        this.transport = transport;
    }

    public House getHouse() {
        return house;
    }

    public void setHouse(House house) {
        this.house = house;
    }
}
