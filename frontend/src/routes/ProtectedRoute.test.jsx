import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it } from 'vitest';
import { AuthProvider, useAuth } from '../context/AuthContext';
import { STORAGE_KEY } from '../api/client';
import ProtectedRoute from './ProtectedRoute';

const SESSION_VALIDE = {
  token: 'jwt-de-test',
  role: 'CLIENT',
  nom: 'Dupont',
  prenom: 'Jean',
  email: 'client@calmaspace.com',
};

function PageProtegeeAvecLogout() {
  const { logout } = useAuth();
  return (
    <div>
      <p>Contenu protege</p>
      <button onClick={logout}>Se deconnecter</button>
    </div>
  );
}

function renderApp() {
  return render(
    <MemoryRouter initialEntries={['/protege']}>
      <AuthProvider>
        <Routes>
          <Route path="/login" element={<p>Page de connexion</p>} />
          <Route
            path="/protege"
            element={
              <ProtectedRoute>
                <PageProtegeeAvecLogout />
              </ProtectedRoute>
            }
          />
        </Routes>
      </AuthProvider>
    </MemoryRouter>
  );
}

describe('ProtectedRoute - apres deconnexion', () => {
  beforeEach(() => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(SESSION_VALIDE));
  });

  it('affiche la page protegee tant que la session est valide', () => {
    renderApp();
    expect(screen.getByText('Contenu protege')).toBeInTheDocument();
  });

  it("redirige vers /login des que l'utilisateur se deconnecte, sans navigation explicite", async () => {
    const user = userEvent.setup();
    renderApp();

    expect(screen.getByText('Contenu protege')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Se deconnecter' }));

    // Meme route ("/protege") qu'avant : c'est ProtectedRoute qui re-evalue
    // isAuthenticated a chaque rendu et bascule vers /login, exactement ce qui
    // se produit quand le navigateur restaure cette route via le bouton retour.
    expect(screen.getByText('Page de connexion')).toBeInTheDocument();
    expect(screen.queryByText('Contenu protege')).not.toBeInTheDocument();
  });
});

describe('ProtectedRoute - controle des roles', () => {
  it("redirige vers /acces-refuse quand le role de l'utilisateur n'est pas autorise", () => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(SESSION_VALIDE)); // role: CLIENT

    render(
      <MemoryRouter initialEntries={['/tarifs']}>
        <AuthProvider>
          <Routes>
            <Route path="/acces-refuse" element={<p>Acces refuse</p>} />
            <Route
              path="/tarifs"
              element={
                <ProtectedRoute allowedRoles={['GERANT', 'AGENT_PAIEMENT']}>
                  <p>Page tarifs</p>
                </ProtectedRoute>
              }
            />
          </Routes>
        </AuthProvider>
      </MemoryRouter>
    );

    expect(screen.getByText('Acces refuse')).toBeInTheDocument();
    expect(screen.queryByText('Page tarifs')).not.toBeInTheDocument();
  });

  it('affiche la page quand le role de l\'utilisateur est autorise', () => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify({ ...SESSION_VALIDE, role: 'AGENT_PAIEMENT' }));

    render(
      <MemoryRouter initialEntries={['/tarifs']}>
        <AuthProvider>
          <Routes>
            <Route path="/acces-refuse" element={<p>Acces refuse</p>} />
            <Route
              path="/tarifs"
              element={
                <ProtectedRoute allowedRoles={['GERANT', 'AGENT_PAIEMENT']}>
                  <p>Page tarifs</p>
                </ProtectedRoute>
              }
            />
          </Routes>
        </AuthProvider>
      </MemoryRouter>
    );

    expect(screen.getByText('Page tarifs')).toBeInTheDocument();
  });
});
