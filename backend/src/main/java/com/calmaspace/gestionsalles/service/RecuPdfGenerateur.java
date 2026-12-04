package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.RecuPaiementResponse;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfWriter;
import com.lowagie.text.pdf.draw.LineSeparator;

import java.io.ByteArrayOutputStream;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * US6.6 CA4 : transforme un reçu de paiement en fichier PDF (bibliothèque OpenPDF).
 *
 * <p>Le contenu reprend exactement celui du reçu affiché par l'agent de paiement
 * (PaiementsPage.jsx) : numéro, date d'émission, client, email, salle, créneau, montant, mode.
 */
public final class RecuPdfGenerateur {

    private static final Locale FRANCAIS = Locale.FRENCH;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", FRANCAIS);
    private static final DateTimeFormatter DATE_HEURE = DateTimeFormatter.ofPattern("d MMMM yyyy 'à' HH:mm", FRANCAIS);
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");

    private static final Font TITRE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 22);
    private static final Font SOUS_TITRE = FontFactory.getFont(FontFactory.HELVETICA, 14);
    private static final Font LIBELLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
    private static final Font TEXTE = FontFactory.getFont(FontFactory.HELVETICA, 11);
    private static final Font PIED = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 10);

    private RecuPdfGenerateur() {
    }

    public static byte[] generer(RecuPaiementResponse recu) {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A5, 40, 40, 40, 40);
        try {
            PdfWriter.getInstance(document, sortie);
            // Métadonnées du fichier (visibles dans les propriétés du PDF)
            document.addTitle("Reçu de paiement " + recu.numero());
            document.addCreator("CalmaSpace");
            document.open();

            Paragraph titre = new Paragraph("CalmaSpace", TITRE);
            titre.setAlignment(Element.ALIGN_CENTER);
            document.add(titre);
            Paragraph sousTitre = new Paragraph("Reçu de paiement", SOUS_TITRE);
            sousTitre.setAlignment(Element.ALIGN_CENTER);
            sousTitre.setSpacingAfter(16);
            document.add(sousTitre);

            ligne(document, "Numéro", recu.numero());
            ligne(document, "Date d'émission", recu.dateEmission().format(DATE_HEURE));
            document.add(new Chunk(new LineSeparator()));
            ligne(document, "Client", recu.clientNom());
            ligne(document, "Email", recu.clientEmail());
            ligne(document, "Salle", recu.salleNom());
            ligne(document, "Créneau", recu.dateReservation().format(DATE) + ", "
                    + recu.heureDebut().format(HEURE) + " – " + recu.heureFin().format(HEURE));
            // Même format que l'écran de l'agent : 3 décimales + « TND »
            ligne(document, "Montant payé", recu.montant().setScale(3, RoundingMode.HALF_UP).toPlainString() + " TND");
            ligne(document, "Mode de paiement", recu.modePaiement());

            Paragraph merci = new Paragraph("Merci pour votre paiement.", PIED);
            merci.setAlignment(Element.ALIGN_CENTER);
            merci.setSpacingBefore(20);
            document.add(merci);
        } catch (DocumentException e) {
            throw new IllegalStateException("Impossible de générer le PDF du reçu " + recu.numero(), e);
        } finally {
            if (document.isOpen()) {
                document.close();
            }
        }
        return sortie.toByteArray();
    }

    /** Une ligne « Libellé : valeur ». */
    private static void ligne(Document document, String libelle, String valeur) throws DocumentException {
        Phrase phrase = new Phrase();
        phrase.add(new Chunk(libelle + " : ", LIBELLE));
        phrase.add(new Chunk(valeur, TEXTE));
        Paragraph paragraphe = new Paragraph(phrase);
        paragraphe.setSpacingAfter(6);
        document.add(paragraphe);
    }
}
