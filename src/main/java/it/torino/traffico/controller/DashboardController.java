package it.torino.traffico.controller;

import it.torino.traffico.model.TrafficDashboardResponse;
import it.torino.traffico.service.TrafficService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Controller MVC per il rendering della dashboard in JSP.
 */
@Controller
public class DashboardController {

    private final TrafficService trafficService;

    public DashboardController(TrafficService trafficService) {
        this.trafficService = trafficService;
    }

    @GetMapping("/")
    public String dashboard(
            @RequestParam(name = "q", required = false, defaultValue = "") String query,
            @RequestParam(name = "stato", required = false, defaultValue = "TUTTI") String stato,
            @RequestParam(name = "soloAttivi", defaultValue = "false") boolean soloAttivi,
            Model model) {
        model.addAttribute("filtroTesto", query);
        model.addAttribute("filtroStato", stato);
        model.addAttribute("filtroSoloAttivi", soloAttivi);

        try {
            TrafficDashboardResponse data = trafficService.getTrafficData(false, query, stato, soloAttivi);
            model.addAttribute("dati", data);
            model.addAttribute("riepilogo", data.summary());
            model.addAttribute("sensori", data.sensors());
            model.addAttribute("erroreCaricamento", null);
        } catch (Exception e) {
            model.addAttribute("dati", null);
            model.addAttribute("riepilogo", null);
            model.addAttribute("sensori", java.util.List.of());
            model.addAttribute("erroreCaricamento", "Impossibile caricare i dati da 5T: " + e.getMessage());
        }

        return "dashboard";
    }
}
