package ru.itmo.soa.flats.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.itmo.soa.flats.dto.AverageNumberOfRoomsResult;
import ru.itmo.soa.flats.dto.CountResult;
import ru.itmo.soa.flats.dto.DeletionResult;
import ru.itmo.soa.flats.dto.FlatPage;
import ru.itmo.soa.flats.model.Flat;
import ru.itmo.soa.flats.model.Transport;
import ru.itmo.soa.flats.service.FlatFilter;
import ru.itmo.soa.flats.service.FlatService;
import ru.itmo.soa.flats.service.FlatSort;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping(value = "/flats", produces = MediaType.APPLICATION_XML_VALUE)
public class FlatController {

    private final FlatService service;

    public FlatController(FlatService service) {
        this.service = service;
    }

    @GetMapping
    public FlatPage getFlats(@ModelAttribute FlatFilter filter,
                             @RequestParam(defaultValue = "0") int pageNumber,
                             @RequestParam(defaultValue = "10") int pageSize,
                             HttpServletRequest request) {
        // sort читается напрямую: @RequestParam List<String> разбил бы одиночное "price,desc" по запятой
        String[] sort = request.getParameterValues("sort");
        List<String> order = sort == null ? List.of() : List.of(sort);
        return service.findPage(filter, FlatSort.parse(order), pageNumber, pageSize);
    }

    @PostMapping
    public ResponseEntity<Flat> createFlat(@ModelAttribute FlatRequest flat, HttpServletRequest request) {
        Flat created = service.create(flat.toFlat());
        URI location = URI.create(request.getContextPath() + "/flats/" + created.getId());
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{id}")
    public Flat getFlatById(@PathVariable long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Flat> updateFlat(@PathVariable long id, @ModelAttribute FlatRequest flat) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.replace(id, flat.toFlat()));
    }

    @PatchMapping("/{id}")
    public Flat patchFlat(@PathVariable long id, @ModelAttribute FlatRequest changes) {
        return service.patch(id, changes::applyTo);
    }

    @DeleteMapping(value = "/{id}", produces = MediaType.ALL_VALUE)
    public ResponseEntity<Void> deleteFlat(@PathVariable long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/by-transport/{transport}")
    public DeletionResult deleteFlatsByTransport(@PathVariable Transport transport) {
        return new DeletionResult(service.deleteByTransport(transport));
    }

    @GetMapping("/average-number-of-rooms")
    public AverageNumberOfRoomsResult getAverageNumberOfRooms() {
        return new AverageNumberOfRoomsResult(service.averageNumberOfRooms());
    }

    @GetMapping("/count-by-house-greater-than")
    public CountResult countFlatsByHouseGreaterThan(@ModelAttribute HouseParams house) {
        return new CountResult(service.countByHouseGreaterThan(house.toHouse()));
    }
}
