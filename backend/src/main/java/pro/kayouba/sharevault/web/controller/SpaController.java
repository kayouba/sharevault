package pro.kayouba.sharevault.web.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Routes de l'application Angular. Quand Spring sert lui-même le front (image unique), un rechargement
 * ou un lien direct sur ces URL doit renvoyer l'application, qui affiche ensuite la bonne page.
 */
@Controller
public class SpaController {

    @GetMapping({"/login", "/register", "/documents", "/documents/{id}", "/s/{token}"})
    public String application() {
        return "forward:/index.html";
    }
}
