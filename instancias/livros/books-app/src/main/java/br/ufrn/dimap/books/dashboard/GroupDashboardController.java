package br.ufrn.dimap.books.dashboard;

import br.ufrn.dimap.siglab.service.GroupDashboardDefinition;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/book-groups/{groupId}")
public class GroupDashboardController {
    private final GroupDashboardService service;

    public GroupDashboardController(GroupDashboardService service) {
        this.service = service;
    }

    @GetMapping("/dashboard")
    public GroupDashboardDefinition.Dashboard getDashboard(@PathVariable("groupId") String groupId,
                                                          Principal reader) {
        return service.getDashboard(reader.getName(), groupId);
    }

    @PutMapping("/completed-readings/{bookId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void completeReading(@PathVariable("groupId") String groupId,
                                @PathVariable("bookId") long bookId, Principal reader) {
        service.completeReading(reader.getName(), groupId, bookId);
    }

    @DeleteMapping("/completed-readings/{bookId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeReading(@PathVariable("groupId") String groupId,
                              @PathVariable("bookId") long bookId, Principal reader) {
        service.removeReading(reader.getName(), groupId, bookId);
    }
}
