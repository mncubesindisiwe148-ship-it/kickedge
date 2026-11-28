package com.kickedge.web;

import com.kickedge.security.AuthUser;
import com.kickedge.service.AnalysisService;
import com.kickedge.service.BetService;
import com.kickedge.service.SafePlayService;
import com.kickedge.service.SlipService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Everything a signed-in user does: analyse, build slips, keep a journal, manage limits. */
@RestController
@RequestMapping("/api")
public class PlayController {

    private final AnalysisService analysis;
    private final SlipService slips;
    private final BetService bets;
    private final SafePlayService safePlay;

    public PlayController(AnalysisService analysis, SlipService slips, BetService bets, SafePlayService safePlay) {
        this.analysis = analysis;
        this.slips = slips;
        this.bets = bets;
        this.safePlay = safePlay;
    }

    @PostMapping("/analysis/evaluate")
    public Dto.EvaluateResponse evaluate(@AuthenticationPrincipal AuthUser u,
                                         @Valid @RequestBody Dto.EvaluateRequest r) {
        return analysis.evaluate(u.id(), r);
    }

    @PostMapping("/slip/evaluate")
    public Dto.SlipResponse slip(@AuthenticationPrincipal AuthUser u, @Valid @RequestBody Dto.SlipRequest r) {
        return slips.evaluate(u.id(), r);
    }

    // ----------------------------------------------------------- journal

    @GetMapping("/bets")
    public List<Dto.BetView> bets(@AuthenticationPrincipal AuthUser u) {
        return bets.list(u.id());
    }

    @GetMapping("/bets/stats")
    public Dto.BetStats stats(@AuthenticationPrincipal AuthUser u) {
        return bets.stats(u.id());
    }

    @PostMapping("/bets")
    public ResponseEntity<Dto.BetView> create(@AuthenticationPrincipal AuthUser u,
                                              @Valid @RequestBody Dto.CreateBetRequest r) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bets.create(u.id(), r));
    }

    @PutMapping("/bets/{id}/settle")
    public Dto.BetView settle(@AuthenticationPrincipal AuthUser u, @PathVariable long id,
                              @Valid @RequestBody Dto.SettleRequest r) {
        return bets.settle(u.id(), id, r);
    }

    @DeleteMapping("/bets/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthUser u, @PathVariable long id) {
        bets.delete(u.id(), id);
        return ResponseEntity.noContent().build();
    }

    // --------------------------------------------------------- safer play

    @GetMapping("/safe-play")
    public Dto.SafePlayView safePlay(@AuthenticationPrincipal AuthUser u) {
        return safePlay.view(u.id());
    }

    @PutMapping("/safe-play/limits")
    public Dto.SafePlayView setLimit(@AuthenticationPrincipal AuthUser u, @Valid @RequestBody Dto.SetLimitRequest r) {
        return safePlay.setLimit(u.id(), r);
    }

    @PostMapping("/safe-play/cooling-off")
    public Dto.SafePlayView coolOff(@AuthenticationPrincipal AuthUser u, @Valid @RequestBody Dto.CoolOffRequest r) {
        return safePlay.coolOff(u.id(), r.days());
    }

    @PostMapping("/safe-play/self-exclude")
    public Dto.SafePlayView selfExclude(@AuthenticationPrincipal AuthUser u,
                                        @Valid @RequestBody Dto.SelfExcludeRequest r) {
        return safePlay.selfExclude(u.id(), r.days());
    }
}
