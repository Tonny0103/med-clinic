package br.com.medclinic.presentation;

import br.com.medclinic.application.AccessDenied;
import br.com.medclinic.application.ProfessionalDirectoryService;
import br.com.medclinic.application.ProfessionalInvitationService;
import br.com.medclinic.application.ProfessionalRegistrationService;
import br.com.medclinic.application.ProfessionalStatusService;
import br.com.medclinic.application.ProfessionalStore;
import br.com.medclinic.domain.Professional;
import br.com.medclinic.domain.RuleViolation;
import jakarta.servlet.http.HttpServletResponse;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class ProfessionalController {
    private final ProfessionalStore store;
    private final ProfessionalRegistrationService registration;
    private final ProfessionalDirectoryService directory;
    private final ProfessionalStatusService statusService;
    private final ProfessionalInvitationService invitations;

    public ProfessionalController(
            ProfessionalStore store,
            ProfessionalRegistrationService registration,
            ProfessionalDirectoryService directory,
            ProfessionalStatusService statusService,
            ProfessionalInvitationService invitations) {
        this.store = store;
        this.registration = registration;
        this.directory = directory;
        this.statusService = statusService;
        this.invitations = invitations;
    }

    @GetMapping("/profissionais")
    String list(
            @RequestParam(defaultValue = "") String name,
            @RequestParam(defaultValue = "") String role,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "0") int page,
            Authentication auth,
            Model model) {
        manager(auth);
        model.addAttribute("results", directory.search(WebSupport.actor(auth), name, role, status, page, 20));
        model.addAttribute("name", name);
        model.addAttribute("role", role);
        model.addAttribute("status", status);
        return "professionals";
    }

    @GetMapping("/profissionais/novo")
    String newForm(Authentication auth, Model model) {
        manager(auth);
        model.addAttribute("form", Map.of("role", "SECRETARIO"));
        model.addAttribute("errors", Map.of());
        model.addAttribute("editing", false);
        return "professional-form";
    }

    @PostMapping("/profissionais")
    String create(
            @RequestParam Map<String, String> form, Authentication auth, Model model, HttpServletResponse response) {
        manager(auth);
        try {
            Professional p = fromForm(form);
            Professional created = registration.create(WebSupport.actor(auth), p);
            return "redirect:/profissionais/" + created.id;
        } catch (RuleViolation error) {
            response.setStatus(422);
            model.addAttribute("form", new HashMap<>(form));
            model.addAttribute("errors", Map.of(error.field, error.getMessage()));
            model.addAttribute("editing", false);
            return "professional-form";
        }
    }

    @GetMapping("/profissionais/{id}/editar")
    String editForm(@PathVariable UUID id, Authentication auth, Model model) {
        manager(auth);
        Professional p = store.find(id).orElseThrow();
        Map<String, String> form = new HashMap<>();
        form.put("name", p.name);
        form.put("cpf", p.cpf);
        form.put("email", p.email);
        form.put("phone", p.phone);
        form.put("role", p.role);
        form.put("crm", p.crm);
        form.put("crmUf", p.crmUf);
        form.put("specialty", p.specialty);
        form.put("version", Long.toString(p.version));
        model.addAttribute("form", form);
        model.addAttribute("errors", Map.of());
        model.addAttribute("editing", true);
        model.addAttribute("professionalId", id);
        return "professional-form";
    }

    @PostMapping("/profissionais/{id}/editar")
    String edit(
            @PathVariable UUID id,
            @RequestParam Map<String, String> form,
            Authentication auth,
            Model model,
            HttpServletResponse response) {
        manager(auth);
        try {
            long version = Long.parseLong(form.getOrDefault("version", "-1"));
            directory.edit(WebSupport.actor(auth), id, version, fromForm(form));
            return "redirect:/profissionais/" + id;
        } catch (RuleViolation | NumberFormatException error) {
            response.setStatus(422);
            model.addAttribute("form", new HashMap<>(form));
            model.addAttribute(
                    "errors", Map.of(error instanceof RuleViolation rule ? rule.field : "version", error.getMessage()));
            model.addAttribute("editing", true);
            model.addAttribute("professionalId", id);
            return "professional-form";
        }
    }

    private Professional fromForm(Map<String, String> form) {
        Professional p = new Professional();
        p.name = form.getOrDefault("name", "");
        p.cpf = form.getOrDefault("cpf", "");
        p.email = form.getOrDefault("email", "");
        p.phone = form.getOrDefault("phone", "");
        p.role = form.getOrDefault("role", "");
        p.crm = form.getOrDefault("crm", "");
        p.crmUf = form.getOrDefault("crmUf", "");
        p.specialty = form.getOrDefault("specialty", "");
        return p;
    }

    @GetMapping("/profissionais/{id}")
    String detail(@PathVariable UUID id, Authentication auth, Model model) {
        manager(auth);
        detailModel(id, model);
        return "professional";
    }

    @PostMapping("/profissionais/{id}/status")
    String status(
            @PathVariable UUID id,
            @RequestParam long version,
            @RequestParam String target,
            Authentication auth,
            Model model,
            HttpServletResponse response) {
        manager(auth);
        try {
            statusService.change(WebSupport.actor(auth), id, version, target);
            return "redirect:/profissionais/" + id;
        } catch (RuleViolation error) {
            response.setStatus(422);
            detailModel(id, model);
            model.addAttribute("actionError", error.getMessage());
            return "professional";
        }
    }

    @PostMapping("/profissionais/{id}/convite")
    String resend(@PathVariable UUID id, Authentication auth, Model model, HttpServletResponse response) {
        manager(auth);
        try {
            invitations.issue(WebSupport.actor(auth), id);
            return "redirect:/profissionais/" + id;
        } catch (RuleViolation error) {
            response.setStatus(422);
            detailModel(id, model);
            model.addAttribute("actionError", error.getMessage());
            return "professional";
        }
    }

    private void detailModel(UUID id, Model model) {
        Professional p = store.find(id).orElseThrow();
        model.addAttribute("p", p);
        model.addAttribute("invite", store.latestInvite(id).orElse(null));
        model.addAttribute("events", store.events(id));
    }

    private void manager(Authentication auth) {
        if (!WebSupport.actor(auth).isManager()) throw new AccessDenied();
    }
}
