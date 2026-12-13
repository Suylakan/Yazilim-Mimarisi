package tr.edu.klu.yurt.event;

/**
 * İzin talebi olaylarını dinleyen bileşenlerin uyguladığı arayüz — <b>Observer</b> deseni.
 *
 * <p><b>Problem:</b> Bir izin talebi oluşturulduğunda, onaylandığında, reddedildiğinde veya iptal
 * edildiğinde birden fazla ekran (öğrenci talep listesi, personelin bekleyen talep sayacı, izinli
 * öğrenci listesi) güncellenmelidir. Servis katmanı bu ekranları doğrudan çağırsaydı
 * {@code service → ui} yönünde ters bağımlılık oluşur ve her yeni ekran servisi değiştirmeyi
 * gerektirirdi.
 *
 * <p><b>Çözüm:</b> Ekranlar ve diğer dinleyiciler bu arayüzü uygulayıp
 * {@link LeaveRequestEventPublisher} örneğine abone olur; servis yalnızca olayı yayınlar ve
 * dinleyicilerin somut türlerini bilmez.
 */
@FunctionalInterface
public interface LeaveRequestObserver {

    /** Bir izin talebi olayı veritabanına kaydedildikten sonra çağrılır. */
    void onLeaveRequestEvent(LeaveRequestEvent event);
}
