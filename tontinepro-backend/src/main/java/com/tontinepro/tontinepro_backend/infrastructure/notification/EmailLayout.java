package com.tontinepro.tontinepro_backend.infrastructure.notification;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Habille le corps texte d'un email dans la mise en page HTML TontinePro
 * (bandeau, carte blanche, bouton, pied de page).
 *
 * <p>Les services continuent d'écrire leurs messages en texte brut ; la mise
 * en forme est déduite du texte :
 * <ul>
 *   <li>les paragraphes sont séparés par une ligne vide ;</li>
 *   <li>un paragraphe composé uniquement de lignes « Libellé : valeur »
 *       devient un tableau récapitulatif ;</li>
 *   <li>une ligne contenant seulement une adresse web devient un bouton ;</li>
 *   <li>les autres adresses web deviennent des liens cliquables ;</li>
 *   <li>la signature « -- / TontinePro » est retirée (le pied de page la remplace).</li>
 * </ul>
 * Si le message ne contient aucun lien, un bouton « Ouvrir TontinePro » est ajouté.
 */
@Component
public class EmailLayout {

    static final String COULEUR = "#4f46e5";

    private static final Pattern URL = Pattern.compile("https?://[^\\s<>\"]*[^\\s<>\".,;:!?)]");
    private static final Pattern LIGNE_URL = Pattern.compile("^\\s*(https?://\\S+)\\s*$");
    /** « Connectez-vous dès maintenant : https://… » — texte terminé par « : » puis une adresse. */
    private static final Pattern TEXTE_PUIS_URL = Pattern.compile("^\\s*(\\S.*:)\\s*(https?://\\S+?)[.]?\\s*$");
    private static final Pattern CLE_VALEUR =
            Pattern.compile("^\\s*(?:[•\\-*]\\s*)?([^:]{1,40}?)\\s*:\\s+(\\S.*)$");

    private final String frontendUrl;

    public EmailLayout(@Value("${app.frontend-url:https://tontinepro.jumpy-tech.uk}") String frontendUrl) {
        this.frontendUrl = frontendUrl;
    }

    /** Produit la page HTML complète de l'email. */
    public String html(String sujet, String corpsTexte) {
        StringBuilder contenu = new StringBuilder();
        boolean contientLien = false;
        String apercu = null;

        for (String paragraphe : paragraphes(corpsTexte)) {
            List<String> lignes = paragraphe.lines().toList();

            if (estSignature(lignes)) continue;
            if (apercu == null) apercu = paragraphe.replaceAll("\\s+", " ");

            if (lignes.size() == 1 && LIGNE_URL.matcher(lignes.get(0)).matches()) {
                contenu.append(bouton(lignes.get(0).trim(), libelleBouton(lignes.get(0))));
                contientLien = true;
            } else if (lignes.size() > 1 && LIGNE_URL.matcher(lignes.get(lignes.size() - 1)).matches()) {
                String url = lignes.get(lignes.size() - 1).trim();
                contenu.append(paragrapheHtml(lignes.subList(0, lignes.size() - 1)));
                contenu.append(bouton(url, libelleBouton(url)));
                contientLien = true;
            } else if (lignes.size() == 1 && TEXTE_PUIS_URL.matcher(lignes.get(0)).matches()) {
                Matcher m = TEXTE_PUIS_URL.matcher(lignes.get(0));
                m.matches();
                contenu.append(paragrapheHtml(List.of(m.group(1).trim())));
                contenu.append(bouton(m.group(2), libelleBouton(m.group(2))));
                contientLien = true;
            } else if (estTableau(lignes)) {
                contenu.append(tableau(lignes));
            } else if (lignes.size() > 1 && lignes.get(0).trim().endsWith(":")
                    && estTableau(lignes.subList(1, lignes.size()))) {
                contenu.append(paragrapheHtml(lignes.subList(0, 1)));
                contenu.append(tableau(lignes.subList(1, lignes.size())));
            } else {
                contientLien |= URL.matcher(paragraphe).find();
                contenu.append(paragrapheHtml(lignes));
            }
        }
        if (!contientLien) {
            contenu.append(bouton(frontendUrl, "Ouvrir TontinePro"));
        }

        return gabarit(sujet, apercu == null ? "" : apercu, contenu.toString());
    }

    // ── Découpage du texte ───────────────────────────────────────────────

    private static List<String> paragraphes(String texte) {
        List<String> resultat = new ArrayList<>();
        if (texte == null) return resultat;
        for (String bloc : texte.strip().split("\\R\\s*\\R")) {
            if (!bloc.isBlank()) resultat.add(bloc.strip());
        }
        return resultat;
    }

    private static boolean estSignature(List<String> lignes) {
        return lignes.size() <= 2
                && lignes.get(0).trim().equals("--")
                && (lignes.size() == 1 || lignes.get(1).trim().equalsIgnoreCase("TontinePro"));
    }

    private static boolean estTableau(List<String> lignes) {
        for (String ligne : lignes) {
            Matcher m = CLE_VALEUR.matcher(ligne);
            if (!m.matches() || m.group(2).startsWith("http")) return false;
        }
        return true;
    }

    private static String libelleBouton(String url) {
        if (url.contains("reset-password")) return "Choisir un nouveau mot de passe";
        if (url.contains("/mon-tour")) return "Voir mon échéancier";
        return url.replaceFirst("/+$", "").matches("https?://[^/]+") ? "Ouvrir TontinePro" : "Ouvrir le lien";
    }

    // ── Blocs HTML ───────────────────────────────────────────────────────

    private static String paragrapheHtml(List<String> lignes) {
        StringBuilder sb = new StringBuilder();
        for (String ligne : lignes) {
            if (!sb.isEmpty()) sb.append("<br>");
            sb.append(liens(echapper(ligne.trim())));
        }
        return "<p style=\"margin:0 0 16px;font-size:15px;line-height:1.6;color:#1f2937;\">"
                + sb + "</p>\n";
    }

    private static String tableau(List<String> lignes) {
        StringBuilder sb = new StringBuilder(
                "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" "
                + "style=\"margin:0 0 20px;border-collapse:collapse;background:#f5f5ff;border-radius:8px;\">\n");
        for (String ligne : lignes) {
            Matcher m = CLE_VALEUR.matcher(ligne);
            m.matches();
            sb.append("<tr><td style=\"padding:8px 14px;font-size:14px;color:#6b7280;white-space:nowrap;\">")
              .append(echapper(m.group(1).trim()))
              .append("</td><td style=\"padding:8px 14px;font-size:14px;color:#111827;font-weight:600;text-align:right;\">")
              .append(echapper(m.group(2).trim()))
              .append("</td></tr>\n");
        }
        return sb.append("</table>\n").toString();
    }

    private static String bouton(String url, String libelle) {
        String href = echapper(url);
        return "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" style=\"margin:8px 0 24px;\"><tr>"
                + "<td style=\"border-radius:8px;background:" + COULEUR + ";\">"
                + "<a href=\"" + href + "\" style=\"display:inline-block;padding:12px 24px;font-size:15px;"
                + "font-weight:600;color:#ffffff;text-decoration:none;border-radius:8px;\">"
                + echapper(libelle) + "</a></td></tr></table>\n"
                + "<p style=\"margin:0 0 16px;font-size:12px;line-height:1.5;color:#6b7280;\">"
                + "Si le bouton ne fonctionne pas, copiez ce lien dans votre navigateur :<br>"
                + "<a href=\"" + href + "\" style=\"color:" + COULEUR + ";word-break:break-all;\">" + href + "</a></p>\n";
    }

    private static String liens(String texteEchappe) {
        return URL.matcher(texteEchappe).replaceAll(r ->
                Matcher.quoteReplacement("<a href=\"" + r.group() + "\" style=\"color:" + COULEUR
                        + ";word-break:break-all;\">" + r.group() + "</a>"));
    }

    private String gabarit(String sujet, String apercu, String contenu) {
        String site = frontendUrl.replaceFirst("^https?://", "");
        return """
                <!DOCTYPE html>
                <html lang="fr">
                <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>%s</title>
                </head>
                <body style="margin:0;padding:0;background:#f3f4f6;font-family:-apple-system,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;">
                <div style="display:none;max-height:0;overflow:hidden;opacity:0;">%s</div>
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f3f4f6;">
                <tr><td align="center" style="padding:24px 12px;">
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:560px;">
                <tr><td style="background:%s;border-radius:12px 12px 0 0;padding:20px 28px;">
                <span style="font-size:20px;font-weight:700;color:#ffffff;letter-spacing:0.3px;">TontinePro</span>
                </td></tr>
                <tr><td style="background:#ffffff;border-radius:0 0 12px 12px;padding:28px;">
                <h1 style="margin:0 0 20px;font-size:19px;line-height:1.4;color:#111827;">%s</h1>
                %s</td></tr>
                <tr><td align="center" style="padding:18px 12px;font-size:12px;line-height:1.5;color:#9ca3af;">
                TontinePro · <a href="%s" style="color:#9ca3af;">%s</a><br>
                Cet email vous est envoyé parce que vous êtes membre d'une tontine sur TontinePro.
                </td></tr>
                </table>
                </td></tr>
                </table>
                </body>
                </html>
                """.formatted(echapper(sujet), echapper(tronquer(apercu, 140)), COULEUR,
                echapper(sujet), contenu, echapper(frontendUrl), echapper(site));
    }

    private static String tronquer(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    static String echapper(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
