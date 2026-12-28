package my.utm.etiqaplus.controller;

import jakarta.servlet.http.HttpSession;
import my.utm.etiqaplus.domain.Customer;
import my.utm.etiqaplus.repository.CustomerRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class AuthController {

    private final CustomerRepository customerRepository;

    public AuthController(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @GetMapping({"/", "/demo-login"})
    public String showLogin(Model model) {
        model.addAttribute("customers", customerRepository.findAll());
        return "demo-login";
    }

    @PostMapping("/demo-login")
    public String login(@RequestParam("customerId") Long customerId, HttpSession session) {
        Customer customer = customerRepository.findById(customerId).orElse(null);
        if (customer == null) {
            return "redirect:/demo-login";
        }
        session.setAttribute("loggedInCustomer", customer);
        return "redirect:/portal";
    }

    @PostMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/demo-login";
    }
}