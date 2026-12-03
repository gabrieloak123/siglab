package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.integration.ScholarClient;
import br.ufrn.dimap.siglab.exception.InvalidInterestAreasException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.List;

@ExtendWith(MockitoExtension.class)
class InterestServiceTest {
    @Mock ScholarClient scholar;
    InterestService service;
    @BeforeEach void setup() { service = new InterestService(scholar); }

    @Test void requiresThreeDistinctNonEmptyAreas() {
        assertThrows(InvalidInterestAreasException.class, () -> service.three(new String[]{"IA", " IA ", "Robótica"}));
        assertThrows(InvalidInterestAreasException.class, () -> service.three(new String[]{"IA", "", "Robótica"}));
        assertArrayEquals(new String[]{"IA", "Robótica", "Visão"}, service.three(new String[]{" IA ", "Robótica", "Visão"}));
    }

    @Test void combinesScholarAreasWithMissingManualArea() {
        when(scholar.interests("author")).thenReturn(List.of("IA", "Robótica"));
        assertArrayEquals(new String[]{"IA", "Robótica", "Visão"},
                service.withScholar("author", new String[]{"Visão"}));
        assertThrows(InvalidInterestAreasException.class, () -> service.withScholar("author", new String[0]));
    }

}
