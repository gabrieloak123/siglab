package br.ufrn.dimap.siglab.service;

public record PostPublishedEvent(
        String groupId,
        Long postId,
        Long publisherUserId,
        String title,
        String description,
        String content,
        String[] tags,
        String[] keywords
) {
}
