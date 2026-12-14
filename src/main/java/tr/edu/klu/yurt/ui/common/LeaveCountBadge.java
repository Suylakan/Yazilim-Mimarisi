package tr.edu.klu.yurt.ui.common;

import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import tr.edu.klu.yurt.event.LeaveRequestEvent;
import tr.edu.klu.yurt.event.LeaveRequestEventPublisher;
import tr.edu.klu.yurt.event.LeaveRequestObserver;
import tr.edu.klu.yurt.exception.AppException;
import tr.edu.klu.yurt.ui.factory.MenuBadge;

import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Menüdeki izin düğmesinin yanında bekleyen talep sayısını gösteren rozet — <b>Observer</b>
 * deseninde, ekran değişse de oturum boyunca yaşayan somut gözlemci.
 *
 * <p><b>Problem:</b> Bir izin talebinin durumu bir ekranda değiştiğinde (öğrenci talep oluşturur
 * veya iptal eder, personel onaylar veya reddeder) o ekranı hiç tanımayan başka bileşenlerin —
 * bu menü sayacının ve açık liste ekranlarının — da güncellenmesi gerekir. Servis bu bileşenleri
 * doğrudan çağırsaydı servis katmanı arayüz sınıflarına bağımlı olur ({@code service → ui}) ve
 * her yeni bileşen için servisin değiştirilmesi gerekirdi.
 *
 * <p><b>Çözüm:</b> Servis yalnızca {@link LeaveRequestEventPublisher}'a olay yayınlar. Bu rozet
 * ve izin ekranları kendileri abone olur; yayıncı onları yalnızca {@link LeaveRequestObserver}
 * arayüzü üzerinden tanır. Rozet, ana ekran açılınca abone olur ({@link #activate()}), çıkışta
 * aboneliği bırakır ({@link #dispose()}).
 *
 * <p>Olaylar uygulamada JavaFX iş parçacığında (düğme işleyicilerinden çağrılan servislerde)
 * yayınlandığı için rozet metni doğrudan güncellenir.
 */
public class LeaveCountBadge implements MenuBadge, LeaveRequestObserver {

    private final ReadOnlyStringWrapper text = new ReadOnlyStringWrapper(this, "text", "");
    private final LeaveRequestEventPublisher publisher;
    private final LongSupplier counter;
    private boolean active;

    /**
     * @param publisher olayların dinleneceği yayıncı
     * @param counter   rozette gösterilecek güncel sayıyı veren fonksiyon (ör. bekleyen talep sayısı)
     */
    public LeaveCountBadge(LeaveRequestEventPublisher publisher, LongSupplier counter) {
        this.publisher = Objects.requireNonNull(publisher, "publisher");
        this.counter = Objects.requireNonNull(counter, "counter");
    }

    @Override
    public ReadOnlyStringProperty textProperty() {
        return text.getReadOnlyProperty();
    }

    @Override
    public void activate() {
        if (!active) {
            active = true;
            publisher.subscribe(this);
            refresh();
        }
    }

    @Override
    public void dispose() {
        active = false;
        publisher.unsubscribe(this);
        text.set("");
    }

    @Override
    public void onLeaveRequestEvent(LeaveRequestEvent event) {
        refresh();
    }

    @Override
    public void refresh() {
        if (!active) {
            return;
        }
        try {
            long count = counter.getAsLong();
            text.set(count > 0 ? String.valueOf(count) : "");
        } catch (AppException e) {
            // Ör. oturum kapanmışsa sayı okunamaz; rozet gizlenir, ekranın geri kalanı etkilenmez.
            text.set("");
        }
    }
}
