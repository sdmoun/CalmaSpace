package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.ParametresRequest;
import com.calmaspace.gestionsalles.dto.ParametresResponse;
import com.calmaspace.gestionsalles.exception.ParametresInvalidesException;
import com.calmaspace.gestionsalles.model.Parametres;
import com.calmaspace.gestionsalles.repository.ParametresRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ParametresServiceTest {

    @Mock
    private ParametresRepository parametresRepository;

    @InjectMocks
    private ParametresService parametresService;

    @Test
    void initialiserParDefautSiVide_creeLaLigneParDefautQuandLaTableEstVide() {
        when(parametresRepository.count()).thenReturn(0L);

        parametresService.initialiserParDefautSiVide();

        ArgumentCaptor<Parametres> captor = ArgumentCaptor.forClass(Parametres.class);
        verify(parametresRepository).save(captor.capture());
        Parametres sauvegarde = captor.getValue();
        assertThat(sauvegarde.getHeureOuverture()).isEqualTo(LocalTime.of(8, 0));
        assertThat(sauvegarde.getHeureFermeture()).isEqualTo(LocalTime.of(22, 0));
        assertThat(sauvegarde.getDureeMaxMinutes()).isEqualTo(120);
        assertThat(sauvegarde.getBattementMinutes()).isEqualTo(15);
    }

    @Test
    void initialiserParDefautSiVide_neRienFaireSiUneLigneExisteDeja() {
        when(parametresRepository.count()).thenReturn(1L);

        parametresService.initialiserParDefautSiVide();

        verify(parametresRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void modifierParametres_refuseFermetureAnterieureOuEgaleAOuverture() {
        ParametresRequest request = new ParametresRequest(LocalTime.of(10, 0), LocalTime.of(10, 0), 120, 15);

        assertThatThrownBy(() -> parametresService.modifierParametres(request))
                .isInstanceOf(ParametresInvalidesException.class);

        verify(parametresRepository, never()).save(org.mockito.ArgumentMatchers.any());
        verify(parametresRepository, never()).findById(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void modifierParametres_accepteEtEnregistreDesValeursValides() {
        Parametres existant = new Parametres(LocalTime.of(8, 0), LocalTime.of(22, 0), 120, 15);
        when(parametresRepository.findById(Parametres.ID_UNIQUE)).thenReturn(Optional.of(existant));
        when(parametresRepository.save(existant)).thenReturn(existant);

        ParametresRequest request = new ParametresRequest(LocalTime.of(9, 0), LocalTime.of(18, 0), 60, 30);
        ParametresResponse response = parametresService.modifierParametres(request);

        assertThat(response.heureOuverture()).isEqualTo(LocalTime.of(9, 0));
        assertThat(response.heureFermeture()).isEqualTo(LocalTime.of(18, 0));
        assertThat(response.dureeMaxMinutes()).isEqualTo(60);
        assertThat(response.battementMinutes()).isEqualTo(30);
        verify(parametresRepository, times(1)).save(existant);
    }

    @Test
    void getParametres_echoueSiAucuneLigneNExiste() {
        when(parametresRepository.findById(Parametres.ID_UNIQUE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> parametresService.getParametres())
                .isInstanceOf(IllegalStateException.class);
    }
}
