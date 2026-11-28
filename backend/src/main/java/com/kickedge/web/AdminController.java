package com.kickedge.web;

import com.kickedge.service.AdminService;
import com.kickedge.service.FixtureService;
import com.kickedge.service.ImportService;
import com.kickedge.service.ModelService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** ADMIN role only (enforced in SecurityConfig). */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final ImportService imports;
    private final FixtureService fixtures;
    private final ModelService model;
    private final AdminService admin;

    public AdminController(ImportService imports, FixtureService fixtures, ModelService model, AdminService admin) {
        this.imports = imports;
        this.fixtures = fixtures;
        this.model = model;
        this.admin = admin;
    }

    @PostMapping(value = "/import/results", consumes = "text/plain")
    public Dto.ImportReport importResults(@RequestBody String csv, @RequestParam(required = false) String league) {
        return imports.importResults(csv, league);
    }

    @PostMapping(value = "/import/fixtures", consumes = "text/plain")
    public Dto.ImportReport importFixtures(@RequestBody String csv, @RequestParam(required = false) String league) {
        return imports.importFixtures(csv, league);
    }

    @GetMapping("/fixtures/pending")
    public List<Dto.FixtureView> pending() {
        return fixtures.awaitingResult();
    }

    @PutMapping("/fixtures/{id}/result")
    public ResponseEntity<Void> setResult(@PathVariable long id, @Valid @RequestBody Dto.SetResultRequest r) {
        fixtures.setResult(id, r.homeGoals(), r.awayGoals());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/refit")
    public ResponseEntity<Void> refit() {
        model.refitAll();
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/users")
    public List<Dto.AdminUserView> users() {
        return admin.listUsers();
    }

    @PutMapping("/users/{id}")
    public Dto.AdminUserView updateUser(@PathVariable long id, @RequestBody Dto.UpdateUserRequest r) {
        return admin.update(id, r);
    }
}
