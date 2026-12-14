package br.com.medclinic.presentation;

import br.com.medclinic.application.ProfessionalInvitationService;
import br.com.medclinic.domain.RuleViolation;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class InvitationController {
    private final ProfessionalInvitationService invitations;

    public InvitationController(ProfessionalInvitationService invitations) {
        this.invitations = invitations;
    }

    @GetMapping("/convites/{token}")
    String form(@PathVariable String token, Model model, HttpServletResponse response) {
        privateHeaders(response);
        model.addAttribute("valid", invitations.valid(token));
        model.addAttribute("token", token);
        model.addAttribute("errors", Map.of());
        return "invitation";
    }

    @PostMapping("/convites/{token}")
    String accept(
            @PathVariable String token,
            @RequestParam(defaultValue = "") String password,
            @RequestParam(defaultValue = "") String confirmation,
            Model model,
            HttpServletResponse response) {
        privateHeaders(response);
        if (!password.equals(confirmation)) {
            response.setStatus(422);
            model.addAttribute("valid", invitations.valid(token));
            model.addAttribute("token", token);
            model.addAttribute("errors", Map.of("password", "As senhas não conferem."));
            return "invitation";
        }
        try {
            invitations.accept(token, password);
            return "redirect:/login?convite";
        } catch (RuleViolation invalid) {
            response.setStatus(422);
            model.addAttribute("valid", invitations.valid(token));
            model.addAttribute("token", token);
            model.addAttribute("errors", Map.of("password", invalid.getMessage()));
            return "invitation";
        }
    }

    private void privateHeaders(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");
    }
}
