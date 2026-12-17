package br.ufrn.dimap.books.dashboard;

import br.ufrn.dimap.siglab.service.GroupDashboardDefinition;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GroupDashboardService {
    private final CompletedReadingRepository readings;
    private final GroupDashboardDefinition<GroupDashboardConfiguration.Context> dashboard;

    public GroupDashboardService(CompletedReadingRepository readings,
                                 GroupDashboardDefinition<GroupDashboardConfiguration.Context> dashboard) {
        this.readings = readings;
        this.dashboard = dashboard;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public GroupDashboardDefinition.Dashboard getDashboard(String email, String groupId) {
        readings.requireMember(email, groupId);
        return dashboard.calculate(groupId);
    }

    @Transactional
    public void completeReading(String email, String groupId, long bookId) {
        long readerId = readings.requireMember(email, groupId);
        if (!readings.bookExists(bookId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Obra não encontrada.");
        }
        readings.add(groupId, readerId, bookId);
    }

    @Transactional
    public void removeReading(String email, String groupId, long bookId) {
        readings.remove(groupId, readings.requireMember(email, groupId), bookId);
    }
}
