package de.tiktak.cookbook.common.web;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Download page of the Android app; CI places the APK at {@code static/app/cookbook.apk}. */
@Controller
class AndroidAppController {

    private final Resource apk;
    private final BuildProperties build;

    AndroidAppController(@Value("classpath:static/app/cookbook.apk") Resource apk,
                         ObjectProvider<BuildProperties> build) {
        this.apk = apk;
        this.build = build.getIfAvailable();
    }

    @GetMapping("/android")
    String page(Model model) {
        model.addAttribute("apkAvailable", apk.exists());
        model.addAttribute("version", build == null ? null : build.getVersion());
        return "android";
    }
}
