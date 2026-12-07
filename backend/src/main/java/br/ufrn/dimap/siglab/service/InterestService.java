package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.exception.InvalidInterestAreasException;
import br.ufrn.dimap.siglab.integration.EmbeddingProvider;
import br.ufrn.dimap.siglab.integration.ResearchProfileProvider;
import br.ufrn.dimap.siglab.model.Post;
import br.ufrn.dimap.siglab.model.ResearchGroup;
import br.ufrn.dimap.siglab.repository.VectorRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class InterestService {
    private final ResearchProfileProvider scholar;
    private final EmbeddingProvider embedding;
    private final VectorRepository vectors;

    public InterestService(ResearchProfileProvider scholar, EmbeddingProvider embedding, VectorRepository vectors) {
        this.scholar = scholar; this.embedding = embedding; this.vectors = vectors;
    }

    public List<String> scholarInterests(String authorId) {
        if (authorId == null || authorId.isBlank()) throw new IllegalArgumentException("author_id é obrigatório.");
        return scholar.interests(authorId.trim());
    }

    public String[] withScholar(String authorId, String[] additional) {
        LinkedHashSet<String> merged = new LinkedHashSet<>();
        scholarInterests(authorId).stream().filter(s -> s != null && !s.isBlank())
                .map(String::trim).limit(3).forEach(merged::add);
        if (additional != null) for (String area : additional)
            if (area != null && !area.isBlank() && merged.size() < 3) merged.add(area.trim());
        return three(merged.toArray(String[]::new));
    }

    public String[] three(String[] values) {
        if (values == null) throw new InvalidInterestAreasException("Informe três áreas de interesse.");
        String[] cleaned = Arrays.stream(values).filter(v -> v != null && !v.isBlank())
                .map(String::trim).collect(java.util.stream.Collectors.toMap(v -> v.toLowerCase(Locale.ROOT), v -> v,
                        (a,b) -> a, LinkedHashMap::new)).values().toArray(String[]::new);
        if (cleaned.length != 3) throw new InvalidInterestAreasException("Informe exatamente três áreas de interesse distintas.");
        if (Arrays.stream(cleaned).anyMatch(value -> value.length() > 255))
            throw new InvalidInterestAreasException("Cada área deve ter no máximo 255 caracteres.");
        return cleaned;
    }

    public String[] discoverFromPosts(List<Post> selected) {
        if (selected == null || selected.isEmpty())
            throw new InvalidInterestAreasException("Selecione ao menos um post para descobrir áreas de interesse.");
        Map<String, String> label = new LinkedHashMap<>();
        Map<String, Integer> score = new LinkedHashMap<>();
        for (Post post : selected) {
            for (String term : terms(post)) {
                String key = normalize(term);
                if (key.isBlank()) continue;
                label.putIfAbsent(key, term.trim());
                score.merge(key, 1, Integer::sum);
            }
        }
        String[] areas = score.entrySet().stream()
                .sorted((a, b) -> {
                    int byScore = Integer.compare(b.getValue(), a.getValue());
                    return byScore != 0 ? byScore : a.getKey().compareTo(b.getKey());
                })
                .limit(3)
                .map(e -> label.get(e.getKey()))
                .toArray(String[]::new);
        return three(areas);
    }

    private List<String> terms(Post post) {
        List<String> terms = new ArrayList<>();
        if (post.getKeywords() != null) terms.addAll(Arrays.asList(post.getKeywords()));
        if (post.getTags() != null) terms.addAll(Arrays.asList(post.getTags()));
        if (terms.isEmpty() && post.getTitle() != null && !post.getTitle().isBlank()) terms.add(post.getTitle().trim());
        return terms;
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    public void index(Long userId, String[] areas) {
        vectors.user(userId, embedding.embed(String.join(", ", three(areas))));
    }

    public void index(ResearchGroup group) { vectors.group(group.getGroup_id(), embedding.embed(String.join(", ", three(group.getResearch_fields())))); }

    public void indexPost(Post post) {
        if (post == null || post.getId() == null) throw new IllegalArgumentException("Post salvo é obrigatório para indexação.");
        String terms = post.getKeywords() == null ? "" : String.join(", ", post.getKeywords());
        String abstractText = post.getDescription();
        if (abstractText == null || abstractText.isBlank()) abstractText = post.getContent();
        String semanticText = (terms + "\n" + (abstractText == null ? "" : abstractText.trim())).trim();
        if (semanticText.isBlank()) throw new IllegalArgumentException("Post precisa de palavras-chave ou resumo para indexação.");
        vectors.post(post.getId(), embedding.embed(semanticText));
    }
}
