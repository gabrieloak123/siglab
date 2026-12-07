package br.ufrn.dimap.siglab.service;

import br.ufrn.dimap.siglab.repository.FollowRepository;
import br.ufrn.dimap.siglab.repository.ResearchGroupRepository;
import br.ufrn.dimap.siglab.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;

@Service
public class FollowerNotificationService {
    private static final Logger log = LoggerFactory.getLogger(FollowerNotificationService.class);
    private static final double MATCH_THRESHOLD = 0.12;

    private final FollowRepository follows;
    private final ResearchGroupRepository groups;
    private final UserRepository users;
    private final EmailService email;
    private final String appBaseUrl;

    public FollowerNotificationService(FollowRepository follows, ResearchGroupRepository groups, UserRepository users,
                                       EmailService email,
                                       @Value("${app.frontend-base-url:http://localhost:3000}") String appBaseUrl) {
        this.follows = follows; this.groups = groups; this.users = users; this.email = email; this.appBaseUrl = appBaseUrl;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void notifyFollowers(PostPublishedEvent event) {
        try {
            String groupName = groups.findById(event.groupId()).map(g -> g.getName()).orElse(event.groupId());
            String postText = text(event);
            Set<Long> notified = new HashSet<>();
            if (event.publisherUserId() != null) notified.add(event.publisherUserId());

            for (FollowRepository.Follower follower : follows.groupFollowers(event.groupId())) {
                send(follower, event, groupName, notified);
            }
            for (FollowRepository.Follower follower : follows.researcherFollowers(event.publisherUserId())) {
                if (matches(follower.interestAreas(), postText)) send(follower, event, groupName, notified);
            }
        } catch (Exception ex) {
            log.warn("Falha ao notificar seguidores do post {}", event.postId(), ex);
        }
    }

    private void send(FollowRepository.Follower follower, PostPublishedEvent event, String groupName, Set<Long> notified) {
        try {
            if (follower == null || follower.id() == null || !notified.add(follower.id())) return;
            if (follower.email() == null || follower.email().isBlank()) return;
            String subject = "[SIGLab] Novo post em " + groupName + ": " + event.title();
            email.sendEmail(follower.email(), subject, body(event, groupName, follower.name()));
        } catch (Exception ex) {
            log.warn("Falha ao notificar seguidor {}", follower == null ? null : follower.email(), ex);
        }
    }

    private boolean matches(String[] interestAreas, String postText) {
        if (interestAreas == null || interestAreas.length == 0) return true;
        Set<String> postTokens = tokens(postText);
        if (postTokens.isEmpty()) return false;
        for (String area : interestAreas) {
            Set<String> interestTokens = tokens(area);
            if (interestTokens.isEmpty()) continue;
            long common = interestTokens.stream().filter(postTokens::contains).count();
            double score = (double) common / interestTokens.size();
            if (score >= MATCH_THRESHOLD) return true;
        }
        return false;
    }

    private String text(PostPublishedEvent event) {
        StringBuilder text = new StringBuilder();
        append(text, event.title());
        append(text, event.description());
        append(text, event.content());
        append(text, event.tags());
        append(text, event.keywords());
        return text.toString();
    }

    private void append(StringBuilder text, String value) {
        if (value != null && !value.isBlank()) text.append(value).append(' ');
    }

    private void append(StringBuilder text, String[] values) {
        if (values == null) return;
        for (String value : values) append(text, value);
    }

    private String body(PostPublishedEvent event, String groupName, String followerName) {
        String publisher = event.publisherUserId() == null
                ? "um membro do grupo"
                : users.findById(event.publisherUserId()).map(u -> u.getName()).orElse("um membro do grupo");
        return "Olá, " + (followerName == null || followerName.isBlank() ? "tudo bem?" : followerName) + "!\n\n"
                + "O grupo " + groupName + " publicou um novo post: \"" + event.title() + "\".\n\n"
                + "Publicado por " + publisher + ".\n\n"
                + "Acesse: " + link(event) + "\n\nEquipe SIGLab";
    }

    private String link(PostPublishedEvent event) {
        String group = URLEncoder.encode(event.groupId(), StandardCharsets.UTF_8).replace("+", "%20");
        return appBaseUrl.replaceAll("/+$", "") + "/groups/" + group + "/posts/" + event.postId();
    }

    private Set<String> tokens(String text) {
        Set<String> tokens = new TreeSet<>();
        for (String word : words(text)) tokens.add(word);
        return tokens;
    }

    private List<String> words(String text) {
        if (text == null) return List.of();
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        List<String> words = new ArrayList<>();
        for (String part : normalized.split("[^\\p{L}\\p{N}]+")) {
            if (!part.isBlank()) words.add(part);
        }
        return words;
    }
}
