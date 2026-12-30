package org.jyaguchi.jato.ui;
import org.jyaguchi.jato.twin.JatoBinding;
import java.util.Locale;
/** Human-readable synthetic batch lifecycle notices; event identity stays in the twin. */
final class BatchNoticeText {
    static String format(JatoBinding.BatchNotice notice){
        if(notice.event()==JatoBinding.BatchEvent.GRAIN_DEPLETED)
            return LocalUI.t("Hopper empty. Finishing collection and slowing down.");
        return LocalUI.t("Grinding complete. Reload grain for the next batch.")+"  ·  "+
            LocalUI.t("Collected")+String.format(Locale.ROOT," %.3f kg  ·  ",notice.collectedKg())+
            LocalUI.t("Active time")+String.format(Locale.ROOT," %.1f s",notice.activeSeconds());
    }
}
