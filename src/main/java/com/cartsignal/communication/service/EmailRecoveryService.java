package com.cartsignal.communication.service;

import com.cartsignal.ingestion.domain.AbandonedCart;
import com.cartsignal.utils.SpintaxParser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Responsible for generating and dispatching cart-abandonment recovery emails.
 *
 * <p>Currently logs the generated content to the console so the rendering
 * pipeline can be validated before a real transport (SendGrid / SMTP) is wired in.
 */
@Slf4j
@Service
public class EmailRecoveryService {

    private static final String RAW_TEMPLATE =
            "{مرحباً | أهلاً بك | تحياتنا} يا {{email}}!\n\n" +
            "{لاحظنا | لفت انتباهنا} أنك {تركت | أغلقت الصفحة وخلّفت} سلة تسوق بقيمة {{cartValue}} دولار.\n\n" +
            "{لا تفوّتك الفرصة! | نحن نحتفظ بها لأجلك. | عُد قبل أن تنفد الكمية!}\n\n" +
            "{استكمل طلبك الآن | أتمّ عمليتك الآن | اضغط هنا للعودة} → https://shop.example.com/cart\n\n" +
            "مع {أطيب التحيات | خالص التقدير},\n" +
            "فريق {CartSignal | المتجر | خدمة العملاء}";

    /**
     * Generates a unique Spintax variation for the given abandoned cart and
     * writes it to the console (stdout + SLF4J INFO).
     *
     * <p>Steps:
     * <ol>
     *   <li>Resolve all {@code {option1 | option2}} groups via {@link SpintaxParser}.</li>
     *   <li>Substitute {@code {{email}}} and {@code {{cartValue}}} placeholders
     *       with the cart's actual values.</li>
     *   <li>Print the final message — replace this block with SendGrid/SMTP later.</li>
     * </ol>
     *
     * @param cart the promoted {@link AbandonedCart} to generate an email for
     */
    public void processAndLogEmail(AbandonedCart cart) {
        String spintaxResolved = SpintaxParser.parse(RAW_TEMPLATE);

        String recipientEmail = cart.getEmail() != null ? cart.getEmail() : "عميلنا العزيز";
        String cartValue      = cart.getCartValue() != null
                ? String.format("%.2f", cart.getCartValue())
                : "غير محدد";

        String finalEmail = spintaxResolved
                .replace("{{email}}", recipientEmail)
                .replace("{{cartValue}}", cartValue);

        log.info("Recovery email generated for visitorId={} | recipient={}",
                cart.getVisitorId(), recipientEmail);

        System.out.println("\n╔══════════════════════════════════════════════════╗");
        System.out.println(  "║           CartSignal — Generated Email           ║");
        System.out.println(  "╚══════════════════════════════════════════════════╝");
        System.out.println("To        : " + recipientEmail);
        System.out.println("VisitorId : " + cart.getVisitorId());
        System.out.println("CartValue : $" + cartValue);
        System.out.println("──────────────────────────────────────────────────");
        System.out.println(finalEmail);
        System.out.println("──────────────────────────────────────────────────\n");
    }
}
