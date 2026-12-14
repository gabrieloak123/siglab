package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.framework.recommendation.SocialRecommendation;
import br.ufrn.dimap.siglab.repository.VectorRepository;
import java.util.List;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

/**
 * Extensão do ponto flexível de recomendação: grupos sugeridos exclusivamente por embeddings
 * (similaridade semântica do perfil/interesses). Pessoas/posts delegam à estratégia de grafo.
 */
@Service
@Primary
public class EmbeddingSocialRecommendation implements SocialRecommendation {
    private final GraphRecommendation graph;
    private final VectorRepository vectors;

    public EmbeddingSocialRecommendation(GraphRecommendation graph, VectorRepository vectors) {
        this.graph = graph;
        this.vectors = vectors;
    }

    @Override
    public List<Long> people(Long userId) {
        return graph.people(userId);
    }

    @Override
    public List<String> groups(Long userId) {
        // exclusivamente por embeddings (pgvector): similaridade entre perfil do usuário e grupos
        return vectors.suggestedGroups(userId);
    }

    @Override
    public List<Long> posts(Long userId, boolean followedOnly) {
        return graph.posts(userId, followedOnly);
    }
}
