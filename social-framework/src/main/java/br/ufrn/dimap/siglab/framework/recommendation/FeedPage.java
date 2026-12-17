package br.ufrn.dimap.siglab.framework.recommendation;

import java.util.List;

public record FeedPage<T>(List<T> items, String nextCursor) {}
