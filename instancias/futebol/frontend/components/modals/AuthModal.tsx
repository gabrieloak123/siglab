import { useState, type FormEvent } from "react";
import Script from "next/script";

import { AlertBanner } from "@/components/ui/AlertBanner";
import { FormField, inputClassName } from "@/components/ui/FormField";
import { Modal } from "@/components/ui/Modal";
import type { Feedback } from "@/hooks/useFeedback";
import type { RegisterPayload } from "@/hooks/useAuth";
import { parseList } from "@/lib/utils";
import { authApi, messageOf } from "@/lib/api";
import type { AuthTab } from "@/types";

interface AuthModalProps {
  open: boolean;
  feedback: Feedback;
  onClose: () => void;
  onLogin: (email: string, password: string) => Promise<boolean>;
  onGoogle: (credential: string, payload: { favoriteTeam: string; followedTeams: string[]; followedLeagues: string[] }) => Promise<boolean>;
  onRegister: (payload: RegisterPayload) => Promise<boolean>;
}

declare global { interface Window { google?: any; } }

export function AuthModal({ open, feedback, onClose, onLogin, onRegister, onGoogle }: AuthModalProps) {
  const [tab, setTab] = useState<AuthTab>("login");
  const [email, setEmail] = useState("");
  const [name, setName] = useState("");
  const [password, setPassword] = useState("");
  const [favoriteTeam, setFavoriteTeam] = useState("");
  const [followedTeams, setFollowedTeams] = useState("");
  const [followedLeagues, setFollowedLeagues] = useState("");
  const [googleCredential, setGoogleCredential] = useState("");
  const googleClientId = process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID;

  if (!open) return null;
  const switchTab = (next: AuthTab) => { setTab(next); feedback.clear(); };

  const payload = () => ({
    name, email, password,
    favoriteTeam: favoriteTeam.trim(),
    followedTeams: parseList(followedTeams),
    followedLeagues: parseList(followedLeagues),
  });

  const handleLogin = async (e: FormEvent) => {
    e.preventDefault();
    if (!email.trim()) { feedback.fail("Por favor, informe seu e-mail."); return; }
    if (await onLogin(email, password)) { setEmail(""); setPassword(""); }
  };

  const handleRegister = async (e: FormEvent) => {
    e.preventDefault();
    if (!name.trim() || !email.trim() || !password.trim() || !favoriteTeam.trim()) {
      feedback.fail("Por favor, preencha nome, e-mail, senha e time do coração.");
      return;
    }
    const registered = await onRegister(payload());
    if (!registered) return;
    setName(""); setEmail(""); setPassword(""); setFavoriteTeam(""); setFollowedTeams(""); setFollowedLeagues("");
  };

  const initGoogle = () => {
    if (!googleClientId || !window.google?.accounts?.id) return;
    window.google.accounts.id.initialize({ client_id: googleClientId, callback: async ({ credential }: { credential: string }) => {
      try {
        const preview = await authApi.googlePreview(credential);
        if (preview.existingUser) { if (await onGoogle(credential, { favoriteTeam: "Não informado", followedTeams: [], followedLeagues: [] })) onClose(); return; }
        setGoogleCredential(credential); setName(preview.name); setEmail(preview.email); setTab("register"); feedback.clear();
      } catch (error) { feedback.fail(messageOf(error, { api: "Falha ao preparar entrada com Google.", network: "Falha de conexão." })); }
    }});
    const target = document.getElementById("siglab-google-button");
    if (target) window.google.accounts.id.renderButton(target, { theme: "outline", size: "large", text: "signin_with" });
  };

  const finishGoogle = async () => {
    if (!favoriteTeam.trim()) { feedback.fail("Informe o time do coração."); return; }
    if (await onGoogle(googleCredential, { favoriteTeam: favoriteTeam.trim(), followedTeams: parseList(followedTeams), followedLeagues: parseList(followedLeagues) })) onClose();
  };

  return (
    <Modal>
      {googleClientId && <Script src="https://accounts.google.com/gsi/client" strategy="afterInteractive" onReady={initGoogle} />}
      <div className="flex border-b border-gray-300 mb-6">
        <button onClick={() => switchTab("login")} className={`flex-1 py-2 font-bold text-sm text-center ${tab === "login" ? "border-b-2 border-[#3E885B] text-[#3E885B]" : "text-gray-500"}`}>Login</button>
        <button onClick={() => switchTab("register")} className={`flex-1 py-2 font-bold text-sm text-center ${tab === "register" ? "border-b-2 border-[#3E885B] text-[#3E885B]" : "text-gray-500"}`}>Cadastrar</button>
      </div>
      <AlertBanner message={feedback.error} variant="error" size="sm" />
      {tab === "login" ? (
        <form onSubmit={handleLogin} className="space-y-4">
          <FormField label="E-mail"><input type="email" required placeholder="seu.email@exemplo.com" value={email} onChange={(e) => setEmail(e.target.value)} className={inputClassName} /></FormField>
          <FormField label="Senha"><input type="password" required value={password} onChange={(e) => setPassword(e.target.value)} className={inputClassName} /></FormField>
          {googleClientId && <div id="siglab-google-button" className="pt-1" />}
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={onClose} className="btn-dark text-sm">Cancelar</button>
            <button type="submit" disabled={feedback.loading} className="btn-green text-sm">{feedback.loading ? "Entrando..." : "Entrar"}</button>
          </div>
        </form>
      ) : (
        <form onSubmit={googleCredential ? (e)=>{e.preventDefault(); void finishGoogle();} : handleRegister} className="space-y-4">
          <FormField label="Nome Completo"><input type="text" required placeholder="Ex: Maria da Silva" value={name} onChange={(e) => setName(e.target.value)} className={inputClassName} disabled={!!googleCredential} /></FormField>
          <FormField label="E-mail"><input type="email" required placeholder="maria@exemplo.com" value={email} onChange={(e) => setEmail(e.target.value)} className={inputClassName} disabled={!!googleCredential} /></FormField>
          {!googleCredential && <FormField label="Senha"><input type="password" required placeholder="Sua senha" value={password} onChange={(e) => setPassword(e.target.value)} className={inputClassName} /></FormField>}
          <FormField label="Time do coração"><input type="text" required placeholder="Ex: Flamengo" value={favoriteTeam} onChange={(e) => setFavoriteTeam(e.target.value)} className={inputClassName} /></FormField>
          <FormField label="Outros times que acompanha (separados por vírgula)"><input type="text" placeholder="Ex: Vasco, Palmeiras" value={followedTeams} onChange={(e) => setFollowedTeams(e.target.value)} className={inputClassName} /></FormField>
          <FormField label="Ligas que acompanha (separadas por vírgula)"><input type="text" placeholder="Ex: Brasileirão, Libertadores" value={followedLeagues} onChange={(e) => setFollowedLeagues(e.target.value)} className={inputClassName} /></FormField>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={onClose} className="btn-dark text-sm">Cancelar</button>
            <button type="submit" disabled={feedback.loading} className="btn-green text-sm">{feedback.loading ? "Salvando..." : googleCredential ? "Concluir com Google" : "Cadastrar"}</button>
          </div>
        </form>
      )}
    </Modal>
  );
}
