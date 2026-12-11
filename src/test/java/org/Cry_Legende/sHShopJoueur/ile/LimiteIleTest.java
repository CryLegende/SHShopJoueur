package org.Cry_Legende.sHShopJoueur.ile;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LimiteIleTest {

    private static final UUID CHEF = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private static final class Avertissements extends Handler {
        final List<String> messages = new ArrayList<>();

        @Override
        public void publish(LogRecord record) {
            this.messages.add(record.getMessage());
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    }

    private static Logger journal(Avertissements avertissements) {
        Logger journal = Logger.getAnonymousLogger();
        journal.setUseParentHandlers(false);
        journal.addHandler(avertissements);
        return journal;
    }

    @Test
    void unEntierDeZeroOuPlusEstAccepte() {
        assertEquals(0, LimiteIle.analyser("0"));
        assertEquals(7, LimiteIle.analyser("7"));
        assertEquals(12, LimiteIle.analyser("  12 "));
    }

    @Test
    void toutLeResteEstRefuse() {
        assertNull(LimiteIle.analyser(null));
        assertNull(LimiteIle.analyser(""));
        assertNull(LimiteIle.analyser("   "));
        assertNull(LimiteIle.analyser("-1"));
        assertNull(LimiteIle.analyser("3.5"));
        assertNull(LimiteIle.analyser("trois"));
        assertNull(LimiteIle.analyser("%example_value%"));
        assertNull(LimiteIle.analyser("99999999999"));
    }

    @Test
    void unTexteVideNImposeRienEtNePrevientJamais() {
        Avertissements avertissements = new Avertissements();
        LimiteIle limite = new LimiteIle(journal(avertissements), (chef, texte) -> "9");
        assertNull(limite.pour("", CHEF));
        assertNull(limite.pour(null, CHEF));
        assertEquals(0, avertissements.messages.size());
    }

    @Test
    void leTexteEstResoluPourLeChefDeLIle() {
        Avertissements avertissements = new Avertissements();
        List<UUID> demandes = new ArrayList<>();
        LimiteIle limite = new LimiteIle(journal(avertissements), (chef, texte) -> {
            demandes.add(chef);
            return texte.equals("%x%") ? " 4 " : texte;
        });
        assertEquals(4, limite.pour("%x%", CHEF));
        assertEquals(6, limite.pour("6", CHEF));
        assertEquals(List.of(CHEF, CHEF), demandes);
        assertEquals(0, avertissements.messages.size());
    }

    @Test
    void unTexteQuiNEstPasUnNombreEstSignaleUneFoisParTexte() {
        Avertissements avertissements = new Avertissements();
        LimiteIle limite = new LimiteIle(journal(avertissements), (chef, texte) -> texte);
        assertNull(limite.pour("%inconnu%", CHEF));
        assertNull(limite.pour("%inconnu%", CHEF));
        assertEquals(1, avertissements.messages.size());
        assertNull(limite.pour("%autre%", CHEF));
        assertEquals(2, avertissements.messages.size());
    }

    @Test
    void unResolveurQuiEchoueNImposeRienEtPrevientUneFois() {
        Avertissements avertissements = new Avertissements();
        LimiteIle limite = new LimiteIle(journal(avertissements), (chef, texte) -> {
            throw new IllegalStateException("boum");
        });
        assertNull(limite.pour("%x%", CHEF));
        assertNull(limite.pour("%x%", CHEF));
        assertEquals(1, avertissements.messages.size());
    }
}
