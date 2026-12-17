package br.ufrn.dimap.books.dashboard;

import br.ufrn.dimap.siglab.model.GroupMetric;
import br.ufrn.dimap.siglab.service.GroupDashboardDefinition;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GroupDashboardConfiguration {
    @Bean
    GroupDashboardDefinition<Context> groupDashboard(CompletedReadingRepository readings) {
        return new GroupDashboardDefinition<>(
                readings::loadDashboard,
                List.of(
                        new GroupMetric<>("completed-readings", "Leituras concluídas",
                                context -> new GroupMetric.Total(context.total())),
                        new GroupMetric<>("readings-by-reader", "Conclusões por leitor",
                                context -> new GroupMetric.Breakdown(context.byReader())),
                        new GroupMetric<>("readings-by-genre", "Conclusões por gênero",
                                context -> new GroupMetric.Breakdown(context.byGenre())),
                        new GroupMetric<>("book-ranking", "Ranking de obras",
                                context -> new GroupMetric.Breakdown(context.byBook()))
                ));
    }

    record Context(long total, List<GroupMetric.Item> byReader,
                   List<GroupMetric.Item> byGenre, List<GroupMetric.Item> byBook) {}
}
