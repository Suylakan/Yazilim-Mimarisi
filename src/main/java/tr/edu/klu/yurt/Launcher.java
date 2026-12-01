package tr.edu.klu.yurt;

/**
 * IDE'den (IntelliJ, Eclipse, VS Code) doğrudan "Run" ile başlatmak için yardımcı sınıf.
 *
 * <p>{@code Application} sınıfından türeyen bir sınıf modül yolu ayarı olmadan çalıştırılınca
 * Java "JavaFX runtime components are missing" hatası verir. {@code Application}'dan türemeyen
 * bu sınıf üzerinden başlatmak bu kontrolü atlatır. Komut satırında {@code mvn javafx:run}
 * kullanılıyorsa bu sınıfa gerek yoktur.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        App.main(args);
    }
}
