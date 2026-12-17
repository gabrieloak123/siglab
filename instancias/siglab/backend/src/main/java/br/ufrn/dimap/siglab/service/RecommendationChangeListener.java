package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.framework.recommendation.RecommendationChange;
import br.ufrn.dimap.siglab.framework.recommendation.SocialRecommendation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class RecommendationChangeListener {
    private static final Logger logger = LoggerFactory.getLogger(RecommendationChangeListener.class);
    private final SocialRecommendation recommendation;

    public RecommendationChangeListener(SocialRecommendation recommendation) {
        this.recommendation = recommendation;
    }

    @TransactionalEventListener
    public void deliver(RecommendationChange change) {
        try {
            recommendation.onChange(change);
        } catch (RuntimeException ex) {
            logger.error("Falha ao entregar evento de recomendação {}", change.kind(), ex);
        }
    }
}
