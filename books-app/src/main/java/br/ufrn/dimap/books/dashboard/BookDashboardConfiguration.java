package br.ufrn.dimap.books.dashboard;

import br.ufrn.dimap.books.dashboard.BookDashboardQueries.Reading;
import br.ufrn.dimap.siglab.model.GroupMetric;
import br.ufrn.dimap.siglab.service.GroupDashboardDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

@Configuration(proxyBeanMethods = false)
class BookDashboardConfiguration {
    @Bean
    GroupDashboardDefinition<List<Reading>> bookDashboard(BookDashboardQueries queries) {
        return new GroupDashboardDefinition<>(queries::completedReadings, List.of(
                new GroupMetric<>("completed-readings", "Livros lidos no grupo",
                        readings -> new GroupMetric.Total(readings.size())),
                new GroupMetric<>("readings-by-reader", "Livros lidos por leitor",
                        readings -> breakdown(readings, reading -> new Dimension(
                                Long.toString(reading.readerId()),
                                reading.currentMember() ? reading.readerName()
                                        : reading.readerName() + " (ex-integrante)"))),
                new GroupMetric<>("readings-by-genre", "Livros lidos por gênero",
                        readings -> breakdown(readings,
                                reading -> new Dimension(reading.genre(), reading.genre()))),
                new GroupMetric<>("most-read-books", "Livros mais lidos do grupo",
                        readings -> breakdown(readings, reading -> new Dimension(
                                Long.toString(reading.bookId()), reading.title())))
        ));
    }

    private static GroupMetric.Breakdown breakdown(
            List<Reading> readings, Function<Reading, Dimension> dimension) {
        var counts = readings.stream().collect(Collectors.groupingBy(
                dimension, Collectors.counting()));

        var items = counts.entrySet().stream()
                .map(entry -> new GroupMetric.Item(
                        entry.getKey().id(), entry.getKey().label(), entry.getValue()))
                .sorted(Comparator.comparingLong(GroupMetric.Item::value).reversed()
                        .thenComparing(GroupMetric.Item::label)
                        .thenComparing(GroupMetric.Item::id))
                .toList();

        return new GroupMetric.Breakdown(items);
    }

    private record Dimension(String id, String label) {}
}
