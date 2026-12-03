package ru.itmo.soa.flats.model;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;

@XmlRootElement(name = "coordinates")
@XmlType(propOrder = {"x", "y"})
public class Coordinates implements java.io.Serializable {

    @NotNull(message = "must be specified")
    @DecimalMax(value = "607", message = "must not be greater than 607")
    private Double x;

    @NotNull(message = "must be specified")
    @DecimalMin(value = "-560", inclusive = false, message = "must be greater than -560")
    private Float y;

    public Coordinates() {}

    public Coordinates(Double x, Float y) {
        this.x = x;
        this.y = y;
    }

    public Coordinates copy() {
        return new Coordinates(x, y);
    }

    public Double getX() {
        return x;
    }

    public void setX(Double x) {
        this.x = x;
    }

    public Float getY() {
        return y;
    }

    public void setY(Float y) {
        this.y = y;
    }
}
