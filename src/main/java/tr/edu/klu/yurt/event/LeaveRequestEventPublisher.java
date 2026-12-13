package tr.edu.klu.yurt.event;

import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * İzin talebi olaylarının yayınlandığı konu (Subject) sınıfı — <b>Observer</b> deseni.
 *
 * <p>Aboneler {@link #subscribe(LeaveRequestObserver)} ile kaydolur, ekran kapatılırken
 * {@link #unsubscribe(LeaveRequestObserver)} ile ayrılır. {@link CopyOnWriteArrayList}
 * kullanıldığı için bildirim sırasında abonelik ekleme/çıkarma güvenlidir; bir gözlemcinin
 * beklenmedik hatası diğer gözlemcilerin bildirim almasını engellemez.
 *
 * <p>Uygulama ekranları ortak {@link #shared()} örneğini kullanır; birim testleri ise birbirini
 * etkilememek için {@code new LeaveRequestEventPublisher()} ile yalıtılmış örnek oluşturur.
 */
public class LeaveRequestEventPublisher {

    private static final LeaveRequestEventPublisher SHARED = new LeaveRequestEventPublisher();

    private final CopyOnWriteArrayList<LeaveRequestObserver> observers = new CopyOnWriteArrayList<>();

    /** Testler için yalıtılmış yeni bir yayıncı oluşturur. */
    public LeaveRequestEventPublisher() {
    }

    /** Uygulama ekranları ve varsayılan servis kurucusu tarafından paylaşılan yayıncı. */
    public static LeaveRequestEventPublisher shared() {
        return SHARED;
    }

    /** Verilen gözlemciyi listeye ekler; aynı gözlemci ikinci kez eklenmez. */
    public void subscribe(LeaveRequestObserver observer) {
        Objects.requireNonNull(observer, "observer");
        observers.addIfAbsent(observer);
    }

    /** Verilen gözlemcinin aboneliğini kaldırır. */
    public void unsubscribe(LeaveRequestObserver observer) {
        if (observer != null) {
            observers.remove(observer);
        }
    }

    /** Kayıtlı gözlemci sayısını döndürür. */
    public int observerCount() {
        return observers.size();
    }

    /**
     * Olayı kayıtlı tüm gözlemcilere sırayla iletir. Yalnızca veritabanı transaction'ı
     * başarıyla commit edildikten sonra çağrılmalıdır.
     */
    public void publish(LeaveRequestEvent event) {
        Objects.requireNonNull(event, "event");
        for (LeaveRequestObserver observer : observers) {
            try {
                observer.onLeaveRequestEvent(event);
            } catch (RuntimeException e) {
                System.err.println("İzin talebi gözlemcisi bildirimi işlerken hata oluştu: " + e.getMessage());
            }
        }
    }
}
