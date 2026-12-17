"use client";

import { useEffect, useState } from "react";
import { matchesApi, messageOf } from "@/lib/api";
import type { MatchSuggestion } from "@/lib/api";

const fmt = (v?: string | null) =>
  v ? new Date(v).toLocaleString("pt-BR", { dateStyle: "short", timeStyle: "short" }) : "Data a definir";

export function MatchSuggestionsPanel() {
  const [items, setItems] = useState<MatchSuggestion[]>([]);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    matchesApi
      .suggestions()
      .then(setItems)
      .catch((e) =>
        setError(
          messageOf(e, {
            api: "Não foi possível carregar os jogos.",
            network: "Falha de conexão ao carregar jogos.",
          })
        )
      )
      .finally(() => setLoading(false));
  }, []);

  return (
    <section className="bg-white border border-gray-300 rounded p-6 mb-6">
      <h2 className="text-xl font-bold mb-1">Próximos jogos para você</h2>
      <p className="text-sm text-gray-600 mb-4">
        Sugestões da próxima semana com base no seu time e nas ligas que você acompanha.
      </p>
      {loading ? (
        <p>Carregando...</p>
      ) : error ? (
        <p className="text-red-700 text-sm">{error}</p>
      ) : items.length === 0 ? (
        <p className="text-sm text-gray-500">Nenhum jogo encontrado para a próxima semana.</p>
      ) : (
        <ul className="space-y-3">
          {items.map((m) => (
            <li key={m.id} className="border border-gray-200 rounded p-3">
              <p className="font-semibold">
                {m.homeTeam} x {m.awayTeam}
              </p>
              <p className="text-sm text-gray-700">
                {m.leagueName}
                {m.round ? ` · ${m.round}` : ""}
              </p>
              <p className="text-sm text-gray-600">
                {fmt(m.matchDate)}
                {m.venue ? ` · ${m.venue}` : ""}
                {m.status ? ` · ${m.status}` : ""}
              </p>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
