package com.tontinepro.tontinepro_backend.infrastructure.notification;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EmailLayoutTest {

    private final EmailLayout layout = new EmailLayout("https://tontinepro.jumpy-tech.uk");

    @Test
    void transformeLesLignesLibelleValeurEnTableau() {
        String html = layout.html("Rapport de tour", """
                Bonjour,

                Tontine     : SIM
                Cagnotte    : 150 000 FCFA
                """);

        assertThat(html).contains("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"margin:0 0 20px;")
                .contains(">Tontine</td>")
                .contains(">150 000 FCFA</td>");
    }

    @Test
    void garderLIntroAvantLeTableau() {
        String html = layout.html("Identifiants", """
                Voici vos identifiants de connexion :
                  • Identifiant : nadine@example.com
                  • Mot de passe temporaire : Ab3:xyz
                """);

        assertThat(html).contains("Voici vos identifiants de connexion :</p>")
                .contains(">Identifiant</td>")
                .contains(">Ab3:xyz</td>");
    }

    @Test
    void uneLigneQuiNEstQuUneAdresseDevientUnBouton() {
        String html = layout.html("Réinitialisation", """
                Cliquez sur le lien ci-dessous :
                https://tontinepro.jumpy-tech.uk/auth/reset-password?token=abc

                https://tontinepro.jumpy-tech.uk/auth/reset-password?token=abc
                """);

        assertThat(html).contains("Choisir un nouveau mot de passe")
                .doesNotContain("Ouvrir TontinePro");
    }

    @Test
    void lesAdressesDansLeTexteDeviennentDesLiensSansLaPonctuationFinale() {
        String html = layout.html("Aide", "Voir https://tontinepro.jumpy-tech.uk/aides. Merci.");

        assertThat(html).contains("<a href=\"https://tontinepro.jumpy-tech.uk/aides\"")
                .contains("</a>. Merci.</p>");
    }

    @Test
    void texteSuiviDUneAdresseDevientTexteEtBouton() {
        String html = layout.html("Bienvenue", "Connectez-vous dès maintenant : https://tontinepro.jumpy-tech.uk");

        assertThat(html).contains("Connectez-vous dès maintenant :</p>")
                .contains(">Ouvrir TontinePro</a>")
                .doesNotContain(">Connectez-vous dès maintenant</td>");
    }

    @Test
    void ajouteUnBoutonQuandLeMessageNaPasDeLien() {
        String html = layout.html("Cotisation reçue", "Votre cotisation a été enregistrée.");

        assertThat(html).contains("Ouvrir TontinePro");
    }

    @Test
    void retireLaSignatureEtEchappeLeHtml() {
        String html = layout.html("Test <b>", """
                Bonjour <script>alert(1)</script>

                --
                TontinePro
                """);

        assertThat(html).doesNotContain("<script>")
                .contains("&lt;script&gt;")
                .contains("<title>Test &lt;b&gt;</title>")
                .doesNotContain("<p style=\"margin:0 0 16px;font-size:15px;line-height:1.6;color:#1f2937;\">--");
    }
}
