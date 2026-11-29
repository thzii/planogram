package com.planogram.planogrambackend.inspection;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.planogram.planogrambackend.inspection.document.embedded.ShelfGeometry;
import com.planogram.planogrambackend.inspection.document.embedded.ShelfGeometry.Divider;
import com.planogram.planogrambackend.inspection.document.embedded.ShelfGeometry.Zone;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class ShelfGeometryTest {
    private ShelfGeometry geometry(List<Divider> lines, boolean confirmed) {
        return new ShelfGeometry("confirmed-shelves-v1", 1200, 900,
                new Zone(.1, .1, .9, .9), lines, confirmed);
    }
    @Test void rejectsCrossingAndUnconfirmedDividers() {
        assertThrows(ResponseStatusException.class, () -> geometry(List.of(new Divider(.3, .7), new Divider(.7, .3)), true).validatedCopy());
        assertThrows(ResponseStatusException.class, () -> geometry(List.of(), false).validatedCopy());
        assertThrows(ResponseStatusException.class, () -> geometry(List.of(new Divider(Double.NaN, .5)), true).validatedCopy());
    }
    @Test void frozenCopySurvivesRequestMutationAndJsonRoundTrip() throws Exception {
        var lines = new ArrayList<>(List.of(new Divider(.4, .45)));
        var copy = geometry(lines, true).validatedCopy();
        lines.clear();
        assertEquals(1, copy.dividers().size());
        var mapper = new ObjectMapper();
        assertEquals(copy, mapper.readValue(mapper.writeValueAsString(copy), ShelfGeometry.class));
    }
    @Test void singleEmptyShelfAndSlopedShelvesAreValid() {
        assertTrue(geometry(List.of(), true).validatedCopy().confirmed());
        assertEquals(2, geometry(List.of(new Divider(.3, .35), new Divider(.6, .7)), true).validatedCopy().dividers().size());
    }
}
