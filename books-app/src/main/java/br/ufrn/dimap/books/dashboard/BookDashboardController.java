package br.ufrn.dimap.books.dashboard;

import br.ufrn.dimap.books.dashboard.BookDashboardQueries.Reading;
import br.ufrn.dimap.siglab.framework.profile.UserProfileDefinition;
import br.ufrn.dimap.siglab.framework.profile.UserProfileRegistry;
import br.ufrn.dimap.siglab.service.GroupDashboardDefinition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/book-groups/{groupId}")
public class BookDashboardController {
    private final GroupDashboardDefinition<List<Reading>> dashboard;
    private final BookReadingRepository readings;
    private final UserProfileDefinition profile;

    public BookDashboardController(
            GroupDashboardDefinition<List<Reading>> dashboard,
            BookReadingRepository readings,
            UserProfileRegistry profiles,
            @Value("${app.profile.default-key}") String profileKey) {
        this.dashboard = dashboard;
        this.readings = readings;
        this.profile = profiles.require(profileKey);
    }

    @GetMapping("/dashboard")
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public GroupDashboardDefinition.Dashboard dashboard(
            @PathVariable("groupId") String groupId, Principal principal) {
        requireMember(readerId(principal, false), groupId);
        return dashboard.calculate(groupId);
    }

    @PutMapping("/readings/{bookId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void record(@PathVariable("groupId") String groupId,
                       @PathVariable("bookId") Long bookId, Principal principal) {
        Long readerId = readerId(principal, true);
        if (!readings.lockGroup(groupId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Grupo não encontrado.");
        }
        requireMember(readerId, groupId);
        if (!readings.lockBook(bookId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Obra não encontrada.");
        }
        readings.record(groupId, readerId, bookId);
    }

    @DeleteMapping("/readings/{bookId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void remove(@PathVariable("groupId") String groupId,
                       @PathVariable("bookId") Long bookId, Principal principal) {
        readings.remove(groupId, readerId(principal, false), bookId);
    }

    private Long readerId(Principal principal, boolean lock) {
        return readings.readerId(principal.getName(), lock)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private void requireMember(Long readerId, String groupId) {
        if (!profile.isMember(readerId, groupId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Apenas membros atuais podem acessar o dashboard ou registrar leituras.");
        }
    }
}
