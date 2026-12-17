package it.alfredo.wegovytracker;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tabella degli alimenti (valori medi per 100 g o 100 ml, indicativi) e utilità
 * per il calcolo delle calorie dei pasti, compresa la lettura della stima IA.
 * Solo Java puro: è testata da UtilTest senza Android.
 */
final class Foods {
    private Foods() {}

    static final class Food {
        final String category, name, portionLabel, unit;
        final double kcal, protein, carbs, fat, portion;
        Food(String category, String name, double kcal, double protein, double carbs, double fat,
             double portion, String portionLabel, String unit) {
            this.category = category; this.name = name; this.kcal = kcal; this.protein = protein;
            this.carbs = carbs; this.fat = fat; this.portion = portion;
            this.portionLabel = portionLabel; this.unit = unit;
        }
        /** Valori per la quantità indicata: {kcal, proteine, carboidrati, grassi}. */
        double[] forAmount(double amount) {
            double k = amount / 100.0;
            return new double[]{kcal * k, protein * k, carbs * k, fat * k};
        }
    }

    // Formato: "# Categoria" oppure "nome;kcal;proteine;carboidrati;grassi;porzione;descrizione porzione[;ml]"
    // Valori per 100 g (o 100 ml per i liquidi), medie da tabelle di composizione degli alimenti.
    private static final String DATA =
            "# Pasta, riso e cereali\n" +
            "Pasta di semola (cruda);353;12.5;71;1.5;80;1 porzione\n" +
            "Pasta integrale (cruda);340;13;64;2.5;80;1 porzione\n" +
            "Pasta all'uovo (cruda);366;13;68;4;80;1 porzione\n" +
            "Pasta cotta;158;5.8;31;0.9;200;1 piatto\n" +
            "Riso (crudo);350;7;78;0.6;80;1 porzione\n" +
            "Riso integrale (crudo);360;7.5;76;2.7;80;1 porzione\n" +
            "Riso cotto;130;2.7;28;0.3;180;1 piatto\n" +
            "Riso basmati (crudo);350;8;77;0.8;80;1 porzione\n" +
            "Farro (crudo);335;15;67;2.5;80;1 porzione\n" +
            "Orzo perlato (crudo);320;10;70;1.4;80;1 porzione\n" +
            "Couscous (crudo);360;13;72;1.5;80;1 porzione\n" +
            "Quinoa (cruda);370;14;64;6;80;1 porzione\n" +
            "Gnocchi di patate;150;4;33;0.3;200;1 piatto\n" +
            "Polenta cotta;70;1.6;15;0.3;250;1 piatto\n" +
            "Fiocchi d'avena;370;13;60;7;40;1 porzione\n" +
            "Muesli;360;10;65;6;40;1 porzione\n" +
            "Corn flakes;380;7;84;0.9;30;1 porzione\n" +
            "# Pane e prodotti da forno\n" +
            "Pane comune;270;8.5;55;1.5;50;1 fetta grande\n" +
            "Pane integrale;245;9;46;3;50;1 fetta grande\n" +
            "Pane in cassetta;265;8;48;4.5;25;1 fetta\n" +
            "Panino (rosetta);290;9;58;2;60;1 panino\n" +
            "Fette biscottate;410;11;78;6;9;1 fetta\n" +
            "Crackers;430;10;70;12;25;1 pacchetto\n" +
            "Gallette di riso;380;8;81;3;8;1 galletta\n" +
            "Grissini;410;12;68;9;20;4 grissini\n" +
            "Taralli;470;9;62;20;30;1 porzione\n" +
            "Piadina;300;8;50;7.5;100;1 piadina\n" +
            "Pizza margherita;250;10;33;8;300;1 pizza\n" +
            "Pizza al taglio;270;10;35;10;150;1 trancio\n" +
            "Focaccia;300;7;45;10;100;1 pezzo\n" +
            "# Colazione e dolci\n" +
            "Biscotti secchi;420;7;75;10;30;5 biscotti\n" +
            "Biscotti frollini;480;7;68;20;30;3 biscotti\n" +
            "Cornetto semplice;410;8;45;22;55;1 cornetto\n" +
            "Cornetto alla crema;380;7;47;18;70;1 cornetto\n" +
            "Merendina;420;6;60;17;35;1 merendina\n" +
            "Torta / ciambellone;380;7;55;15;80;1 fetta\n" +
            "Crostata di marmellata;400;5.5;62;15;80;1 fetta\n" +
            "Tiramisù;280;6;28;16;120;1 porzione\n" +
            "Panettone;340;7;56;11;80;1 fetta\n" +
            "Pandoro;410;8;55;18;80;1 fetta\n" +
            "Gelato alla crema;210;3.8;25;11;100;1 coppetta\n" +
            "Gelato alla frutta;140;1;30;2;100;1 coppetta\n" +
            "Cioccolato fondente;560;7.5;36;41;20;2 quadretti\n" +
            "Cioccolato al latte;540;7;58;31;20;2 quadretti\n" +
            "Crema spalmabile cacao e nocciole;540;6;57;31;15;1 cucchiaio\n" +
            "Marmellata;250;0.5;60;0;20;1 cucchiaio\n" +
            "Miele;304;0.5;80;0;8;1 cucchiaino\n" +
            "Zucchero;392;0;100;0;5;1 cucchiaino\n" +
            "Barretta ai cereali;400;6;70;11;25;1 barretta\n" +
            "Barretta proteica;350;33;35;10;60;1 barretta\n" +
            "# Carne\n" +
            "Petto di pollo (crudo);110;23;0;1.5;150;1 porzione\n" +
            "Petto di pollo (cotto);165;31;0;3.6;130;1 porzione\n" +
            "Cosce di pollo;190;18;0;13;150;1 porzione\n" +
            "Petto di tacchino;107;24;0;1;150;1 porzione\n" +
            "Manzo magro;130;21;0;5;150;1 porzione\n" +
            "Bistecca di manzo;180;25;0;8.5;180;1 bistecca\n" +
            "Macinato magro di manzo;140;21;0;6;120;1 porzione\n" +
            "Macinato misto;230;18;0;17;120;1 porzione\n" +
            "Hamburger di manzo;230;18;0;17;100;1 hamburger\n" +
            "Lonza di maiale;150;21;0;7;150;1 porzione\n" +
            "Salsiccia;300;15;1;26;100;1 salsiccia\n" +
            "Wurstel;270;12;2;24;100;2 wurstel\n" +
            "Cotoletta impanata;260;17;15;14;150;1 cotoletta\n" +
            "Coniglio;140;21;0;6;150;1 porzione\n" +
            "Agnello;180;19;0;11;150;1 porzione\n" +
            "Vitello;110;21;0;3;150;1 porzione\n" +
            "# Salumi\n" +
            "Prosciutto crudo;250;26;0;16;50;4 fette\n" +
            "Prosciutto cotto;160;20;1;8;50;3 fette\n" +
            "Bresaola;150;32;0;2;50;1 porzione\n" +
            "Speck;300;28;0.5;20;50;1 porzione\n" +
            "Mortadella;310;15;1;28;50;3 fette\n" +
            "Salame;400;26;1;33;30;6 fette\n" +
            "Fesa di tacchino affettata;100;19;1;2;50;4 fette\n" +
            "# Pesce\n" +
            "Merluzzo / nasello;75;17;0;0.5;150;1 porzione\n" +
            "Salmone;185;20;0;12;150;1 porzione\n" +
            "Salmone affumicato;150;25;0;5;50;1 porzione\n" +
            "Tonno all'olio (sgocciolato);200;25;0;11;80;1 scatoletta\n" +
            "Tonno al naturale;110;25;0;1;80;1 scatoletta\n" +
            "Tonno fresco;130;23;0;4;150;1 porzione\n" +
            "Orata / branzino;120;20;0;4.5;150;1 porzione\n" +
            "Sgombro;170;19;0;11;150;1 porzione\n" +
            "Gamberi;80;18;0.5;0.8;150;1 porzione\n" +
            "Calamari;80;16;2;1;150;1 porzione\n" +
            "Cozze (sgusciate);85;12;3.5;2.5;150;1 porzione\n" +
            "Bastoncini di pesce;200;12;17;9;100;4 bastoncini\n" +
            "Sushi misto;150;6;25;2.5;200;8 pezzi\n" +
            "# Uova, latte e formaggi\n" +
            "Uovo;140;12.5;0.5;10;60;1 uovo\n" +
            "Albume;45;10.5;0.7;0.2;30;1 albume\n" +
            "Frittata;180;11;1;15;120;1 porzione\n" +
            "Latte intero;64;3.3;4.9;3.6;200;1 tazza;ml\n" +
            "Latte parzialmente scremato;46;3.4;5;1.6;200;1 tazza;ml\n" +
            "Latte scremato;35;3.5;5;0.2;200;1 tazza;ml\n" +
            "Bevanda di soia;40;3.3;2.5;1.8;200;1 tazza;ml\n" +
            "Bevanda d'avena;45;1;7;1.5;200;1 tazza;ml\n" +
            "Yogurt bianco intero;65;3.8;4.5;3.5;125;1 vasetto\n" +
            "Yogurt alla frutta;95;3.5;14;2.5;125;1 vasetto\n" +
            "Yogurt greco 0%;57;10;4;0.2;170;1 vasetto\n" +
            "Yogurt greco intero;95;9;3.5;5;170;1 vasetto\n" +
            "Skyr;63;11;4;0.2;150;1 vasetto\n" +
            "Kefir;60;3.4;4;3;200;1 bicchiere;ml\n" +
            "Parmigiano / grana;390;33;0;28;10;1 cucchiaio grattugiato\n" +
            "Mozzarella;250;18;1;19.5;125;1 mozzarella\n" +
            "Mozzarella light;165;20;1;9;125;1 mozzarella\n" +
            "Ricotta;146;8.8;3.5;10.9;100;1 porzione\n" +
            "Fiocchi di latte;100;12;3;4.5;150;1 vasetto\n" +
            "Stracchino;300;18.5;0;25;50;1 porzione\n" +
            "Formaggio spalmabile;225;5.4;4;21;30;1 porzione\n" +
            "Formaggio spalmabile light;140;7;5;10;30;1 porzione\n" +
            "Scamorza;330;25;1;25;50;1 porzione\n" +
            "Feta;265;14;4;21;50;1 porzione\n" +
            "Formaggio stagionato;400;28;0;32;50;1 porzione\n" +
            "Burro;740;0.8;0.6;82;10;1 noce\n" +
            "Panna da cucina;205;2.5;3.5;20;25;1 porzione;ml\n" +
            "# Legumi e proteine vegetali\n" +
            "Ceci (lessati o in scatola);120;7;17;2.5;150;1 porzione\n" +
            "Lenticchie (cotte);115;9;17;0.4;150;1 porzione\n" +
            "Fagioli (cotti o in scatola);100;7;15;0.5;150;1 porzione\n" +
            "Piselli;75;5.5;10;0.4;150;1 porzione\n" +
            "Edamame;120;11;9;5;100;1 porzione\n" +
            "Hummus;240;7;14;17;50;1 porzione\n" +
            "Tofu;120;12.5;1.5;7;100;1 porzione\n" +
            "Tempeh;190;19;9;11;100;1 porzione\n" +
            "Seitan;120;23;4;1.5;100;1 porzione\n" +
            "Proteine in polvere;380;78;7;6;30;1 misurino\n" +
            "# Verdura\n" +
            "Insalata / lattuga;15;1.4;2.2;0.2;80;1 piatto\n" +
            "Pomodori;18;0.9;3.9;0.2;150;1 porzione\n" +
            "Zucchine;17;1.2;3.1;0.3;200;1 porzione\n" +
            "Carote;41;0.9;9.6;0.2;100;1 carota grande\n" +
            "Broccoli;34;2.8;7;0.4;200;1 porzione\n" +
            "Cavolfiore;25;1.9;5;0.3;200;1 porzione\n" +
            "Spinaci;23;2.9;3.6;0.4;200;1 porzione\n" +
            "Melanzane;25;1;6;0.2;200;1 porzione\n" +
            "Peperoni;26;1;6;0.3;150;1 peperone\n" +
            "Funghi;22;3.1;3.3;0.3;150;1 porzione\n" +
            "Fagiolini;31;1.8;7;0.2;200;1 porzione\n" +
            "Finocchi;31;1.2;7.3;0.2;200;1 finocchio\n" +
            "Cetrioli;15;0.7;3.6;0.1;150;1 cetriolo\n" +
            "Cipolla;40;1.1;9.3;0.1;50;mezza cipolla\n" +
            "Carciofi;47;3.3;10.5;0.2;150;1 porzione\n" +
            "Asparagi;20;2.2;3.9;0.1;150;1 porzione\n" +
            "Mais dolce;86;3.3;19;1.4;80;1 porzione\n" +
            "Patate;80;2;18;0.1;200;1 porzione\n" +
            "Patate al forno;150;2.5;22;6;200;1 porzione\n" +
            "Patatine fritte;310;3.5;41;15;150;1 porzione\n" +
            "Patatine in busta;540;6;50;35;30;1 busta piccola\n" +
            "Verdure grigliate (con olio);70;1.5;6;4.5;200;1 porzione\n" +
            "Minestrone di verdure;50;2;7;1.5;300;1 piatto\n" +
            "# Frutta\n" +
            "Mela;52;0.3;14;0.2;180;1 mela\n" +
            "Banana;89;1.1;23;0.3;120;1 banana\n" +
            "Arancia;47;0.9;12;0.1;180;1 arancia\n" +
            "Mandarino / clementina;50;0.8;12;0.3;80;1 frutto\n" +
            "Pera;57;0.4;15;0.1;170;1 pera\n" +
            "Kiwi;61;1.1;15;0.5;75;1 kiwi\n" +
            "Fragole;32;0.7;7.7;0.3;150;1 porzione\n" +
            "Uva;69;0.7;18;0.2;150;1 grappolo\n" +
            "Ananas;50;0.5;13;0.1;150;1 porzione\n" +
            "Pesca;39;0.9;9.5;0.3;150;1 pesca\n" +
            "Albicocche;48;1.4;11;0.4;100;3 albicocche\n" +
            "Anguria;30;0.6;7.5;0.2;300;1 fetta\n" +
            "Melone;34;0.8;8;0.2;200;1 fetta\n" +
            "Ciliegie;63;1;16;0.2;150;1 porzione\n" +
            "Frutti di bosco;45;1;10;0.4;100;1 porzione\n" +
            "Prugne;46;0.7;11;0.3;100;2 prugne\n" +
            "Cachi;70;0.6;18;0.2;200;1 caco\n" +
            "Fichi;74;0.8;19;0.3;100;2 fichi\n" +
            "Avocado;160;2;8.5;15;100;mezzo avocado\n" +
            "Datteri secchi;280;2.5;75;0.4;30;3 datteri\n" +
            "Uvetta;300;3;79;0.5;30;1 porzione\n" +
            "# Frutta secca e semi\n" +
            "Mandorle;600;22;9.5;50;30;1 manciata\n" +
            "Noci;654;15;7;65;30;1 manciata\n" +
            "Nocciole;630;15;9;61;30;1 manciata\n" +
            "Arachidi;570;26;12;49;30;1 manciata\n" +
            "Pistacchi;570;20;18;46;30;1 manciata\n" +
            "Anacardi;580;18;30;44;30;1 manciata\n" +
            "Burro di arachidi;590;25;15;50;15;1 cucchiaio\n" +
            "Semi di chia;490;17;8;31;10;1 cucchiaio\n" +
            "# Condimenti e salse\n" +
            "Olio extravergine d'oliva;899;0;0;99.9;10;1 cucchiaio\n" +
            "Maionese;700;1;1;76;15;1 cucchiaio\n" +
            "Ketchup;110;1.2;25;0.2;15;1 cucchiaio\n" +
            "Pesto;450;5;6;45;30;1 porzione\n" +
            "Passata di pomodoro;25;1.3;4;0.2;100;1 porzione\n" +
            "Sugo di pomodoro pronto;50;1.5;7;2;100;1 porzione\n" +
            "Ragù;130;8;5;9;100;1 porzione\n" +
            "# Piatti pronti\n" +
            "Pasta al pomodoro;155;5;27;3.2;250;1 piatto\n" +
            "Pasta al ragù;170;7.5;23;5.5;280;1 piatto\n" +
            "Pasta alla carbonara;240;10;25;11;250;1 piatto\n" +
            "Pasta al pesto;220;6;28;9.5;250;1 piatto\n" +
            "Pasta e fagioli;110;5;17;2.5;300;1 piatto\n" +
            "Lasagne;165;8;14;8.5;300;1 porzione\n" +
            "Risotto;150;3.5;22;5;250;1 piatto\n" +
            "Insalata di riso;170;5;25;5.5;250;1 piatto\n" +
            "Zuppa di legumi;90;5;13;2;300;1 piatto\n" +
            "Insalatona (tonno o uova);100;8;4;6;300;1 piatto\n" +
            "Poke bowl;140;8;17;4.5;400;1 bowl\n" +
            "Panino al prosciutto;270;13;37;7.5;110;1 panino\n" +
            "Tramezzino;250;9;25;12;100;1 tramezzino\n" +
            "Toast prosciutto e formaggio;280;14;28;12;120;1 toast\n" +
            "Hamburger (panino);250;13;26;10;200;1 panino\n" +
            "Kebab;215;11;20;10;350;1 kebab\n" +
            "# Bevande\n" +
            "Caffè espresso;9;0.1;1.7;0.2;30;1 tazzina;ml\n" +
            "Cappuccino;46;2.5;3.8;2.3;150;1 tazza;ml\n" +
            "Tè o tisana (senza zucchero);1;0;0.3;0;250;1 tazza;ml\n" +
            "Succo d'arancia;45;0.7;10;0.2;200;1 bicchiere;ml\n" +
            "Succo di frutta;55;0.3;13;0.1;200;1 bicchiere;ml\n" +
            "Bibita gassata zuccherata;42;0;10.6;0;330;1 lattina;ml\n" +
            "Bibita zero;0.4;0;0;0;330;1 lattina;ml\n" +
            "Birra;43;0.5;3.6;0;330;1 bottiglia piccola;ml\n" +
            "Vino rosso;85;0.1;2.6;0;125;1 bicchiere;ml\n" +
            "Vino bianco;82;0.1;2.6;0;125;1 bicchiere;ml\n" +
            "Prosecco;75;0.2;1.5;0;125;1 calice;ml\n" +
            "Spritz;70;0;8;0;200;1 bicchiere;ml\n" +
            "Superalcolico (gin, vodka, rum);230;0;0;0;40;1 bicchierino;ml\n";

    private static List<Food> all;

    static synchronized List<Food> all() {
        if (all != null) return all;
        List<Food> out = new ArrayList<>();
        String cat = "";
        for (String line : DATA.split("\n")) {
            line = line.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("#")) { cat = line.substring(1).trim(); continue; }
            String[] p = line.split(";");
            out.add(new Food(cat, p[0], d(p[1]), d(p[2]), d(p[3]), d(p[4]), d(p[5]), p[6],
                    p.length > 7 ? p[7] : "g"));
        }
        all = out;
        return out;
    }

    static Food byName(String name) {
        for (Food f : all()) if (f.name.equals(name)) return f;
        return null;
    }

    /** Minuscolo e senza accenti, per cercare "caffe" e trovare "Caffè". */
    static String norm(String s) {
        String n = Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return n.toLowerCase(Locale.ITALIAN).trim();
    }

    /**
     * Cerca per parole: ogni parola cercata deve comparire nel nome.
     * Prima i nomi che iniziano con la ricerca, poi quelli con una parola che inizia così, poi il resto.
     */
    static List<Food> search(String query, int limit) {
        String q = norm(query);
        List<Food> starts = new ArrayList<>(), word = new ArrayList<>(), other = new ArrayList<>();
        if (q.isEmpty()) return new ArrayList<>(all());
        String[] terms = q.split("\\s+");
        for (Food f : all()) {
            String n = norm(f.name);
            boolean ok = true;
            for (String t : terms) if (!n.contains(t)) { ok = false; break; }
            if (!ok) continue;
            if (n.startsWith(q)) starts.add(f);
            else if (n.contains(" " + terms[0]) || n.contains("/" + terms[0]) || n.contains("(" + terms[0])) word.add(f);
            else other.add(f);
        }
        List<Food> out = new ArrayList<>(starts); out.addAll(word); out.addAll(other);
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    // ---------- stima IA ----------

    static final String AI_SYSTEM_PROMPT =
            "Sei un esperto di nutrizione. Stima i valori nutrizionali del pasto descritto dall'utente, "
            + "usando tabelle di composizione degli alimenti italiane. Se le quantità non sono indicate, "
            + "usa porzioni medie italiane; se è indicato il peso a crudo o a cotto, tienine conto. "
            + "Rispondi SOLO con un oggetto JSON, senza altro testo, con questo formato: "
            + "{\"kcal\": numero intero, \"proteine\": grammi, \"carboidrati\": grammi, \"grassi\": grammi, "
            + "\"dettaglio\": \"elenco breve degli alimenti con quantità stimate e kcal di ciascuno\"}";

    static final String AI_PHOTO_PROMPT =
            "Sei un esperto di nutrizione. Nella foto c'è un pasto: riconosci gli alimenti, stima le porzioni "
            + "dalle dimensioni visibili (piatto, posate, confezioni) e calcola i valori nutrizionali usando tabelle "
            + "di composizione degli alimenti italiane. Considera anche le eventuali note dell'utente. "
            + "Se la foto non mostra cibo, rispondi con kcal 0 e spiegalo nel dettaglio. "
            + "Rispondi SOLO con un oggetto JSON, senza altro testo, con questo formato: "
            + "{\"descrizione\": \"nome breve del pasto con quantità stimate\", \"kcal\": numero intero, "
            + "\"proteine\": grammi, \"carboidrati\": grammi, \"grassi\": grammi, "
            + "\"dettaglio\": \"elenco breve degli alimenti con quantità stimate e kcal di ciascuno\"}";

    /** Un campo testo della risposta IA (es. "descrizione"), o "" se manca. */
    static String parseAiString(String text, String key) {
        if (text == null) return "";
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(text);
        if (!m.find()) return "";
        return m.group(1).replace("\\n", "\n").replace("\\\"", "\"").replace("\\/", "/").replace("\\\\", "\\").trim();
    }

    /**
     * Legge la risposta dell'IA: {kcal, proteine, carboidrati, grassi}, oppure null se mancano le kcal.
     * Accetta anche nomi inglesi, numeri tra virgolette e testo intorno al JSON.
     */
    static double[] parseAiNutrition(String text) {
        if (text == null) return null;
        Double kcal = num(text, "kcal", "calorie", "calories", "energia");
        if (kcal == null || kcal < 0 || kcal > 20000) return null;
        return new double[]{kcal,
                orZero(num(text, "proteine", "protein", "proteins")),
                orZero(num(text, "carboidrati", "carbs", "carbohydrates")),
                orZero(num(text, "grassi", "fat", "fats", "lipidi"))};
    }

    /** Il campo "dettaglio" della risposta IA, o "" se manca. */
    static String parseAiDetail(String text) {
        String d = parseAiString(text, "dettaglio");
        return d.isEmpty() ? parseAiString(text, "detail") : d;
    }

    private static Double num(String text, String... keys) {
        for (String k : keys) {
            Matcher m = Pattern.compile("\"" + k + "\"\\s*:\\s*\"?\\s*(-?\\d+(?:[.,]\\d+)?)", Pattern.CASE_INSENSITIVE).matcher(text);
            if (m.find()) return Double.parseDouble(m.group(1).replace(',', '.'));
        }
        return null;
    }

    private static double orZero(Double v) { return v == null || v < 0 ? 0 : v; }

    private static double d(String s) { return Double.parseDouble(s.trim()); }
}
