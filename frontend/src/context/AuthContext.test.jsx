import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it } from 'vitest';
import { AuthProvider, useAuth } from './AuthContext';
import { STORAGE_KEY } from '../api/client';

function AuthProbe() {
  const { auth, isAuthenticated, logout } = useAuth();
  return (
    <div>
      <p>authentifie: {String(isAuthenticated)}</p>
      <p>role: {auth?.role ?? 'aucun'}</p>
      <button onClick={logout}>Se deconnecter</button>
    </div>
  );
}

const SESSION_VALIDE = {
  token: 'jwt-de-test',
  role: 'CLIENT',
  nom: 'Dupont',
  prenom: 'Jean',
  email: 'client@calmaspace.com',
};

describe('AuthContext - logout', () => {
  beforeEach(() => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(SESSION_VALIDE));
  });

  it("demarre authentifie quand une session valide est en localStorage", () => {
    render(
      <AuthProvider>
        <AuthProbe />
      </AuthProvider>
    );

    expect(screen.getByText('authentifie: true')).toBeInTheDocument();
    expect(screen.getByText('role: CLIENT')).toBeInTheDocument();
  });

  it("logout() vide le localStorage ET l'etat d'authentification en memoire", async () => {
    const user = userEvent.setup();

    render(
      <AuthProvider>
        <AuthProbe />
      </AuthProvider>
    );

    expect(localStorage.getItem(STORAGE_KEY)).not.toBeNull();

    await user.click(screen.getByRole('button', { name: 'Se deconnecter' }));

    // Etat React mis a jour : plus authentifie, plus de role.
    expect(screen.getByText('authentifie: false')).toBeInTheDocument();
    expect(screen.getByText('role: aucun')).toBeInTheDocument();

    // Stockage navigateur egalement vide, pas seulement l'etat React.
    expect(localStorage.getItem(STORAGE_KEY)).toBeNull();
  });
});
