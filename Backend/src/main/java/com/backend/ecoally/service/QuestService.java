package com.backend.ecoally.service;

import com.backend.ecoally.exception.AppException;
import com.backend.ecoally.model.Quest;
import com.backend.ecoally.model.QuestProgress;
import com.backend.ecoally.repository.QuestProgressRepository;
import com.backend.ecoally.repository.QuestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

@Service
@RequiredArgsConstructor
public class QuestService {

    private final QuestRepository questRepository;
    private final QuestProgressRepository questProgressRepository;
    private final PointsService pointsService;

    private LocalDateTime[] getPeriodBoundaries(Quest.QuestType type) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start, end;

        switch (type) {
            case DAILY -> {
                LocalDate today = now.toLocalDate();
                start = today.atStartOfDay();
                end = today.atTime(23, 59, 59);
            }
            case WEEKLY -> {
                LocalDate monday = now.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                start = monday.atStartOfDay();
                end = monday.plusDays(6).atTime(23, 59, 59);
            }
            default -> {
                start = LocalDateTime.of(1970, 1, 1, 0, 0);
                end = LocalDateTime.of(2099, 12, 31, 23, 59, 59);
            }
        }

        return new LocalDateTime[] { start, end };
    }

    private QuestProgress progressFor(Long studentId, Quest quest) {
        LocalDateTime[] period = getPeriodBoundaries(quest.getType());
        return questProgressRepository
                .findByStudentIdAndQuestIdAndPeriodStartAndPeriodEnd(
                        studentId, quest.getId(), period[0], period[1])
                .orElseGet(() -> {
                    QuestProgress p = new QuestProgress();
                    p.setStudentId(studentId);
                    p.setQuestId(quest.getId());
                    p.setProgress(0);
                    p.setPeriodStart(period[0]);
                    p.setPeriodEnd(period[1]);
                    return p;
                });
    }

    @Transactional
    public List<Map<String, Object>> getActiveQuests(Long studentId) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Quest quest : questRepository.findByIsActiveTrue()) {
            QuestProgress progress = progressFor(studentId, quest);
            if (progress.getId() == null) progress = questProgressRepository.save(progress);
            Map<String, Object> entry = new HashMap<>();
            entry.put("quest", quest);
            entry.put("progress", progress);
            result.add(entry);
        }
        return result;
    }

    /**
     * Advances every active quest that tracks this action, whatever its period
     * (daily, weekly or epic). Quests that need a perfect score only move when
     * perfectScore is true.
     */
    @Transactional
    public void recordAction(Long studentId, Quest.QuestAction action, boolean perfectScore) {
        for (Quest quest : questRepository.findByIsActiveTrue()) {
            if (quest.getAction() != action) continue;
            if (quest.isRequiresPerfectScore() && !perfectScore) continue;
            QuestProgress progress = progressFor(studentId, quest);
            if (progress.isCompleted()) continue;
            setProgress(progress, progress.getProgress() + 1, quest.getTarget());
        }
    }

    /** Streak quests mirror the current streak instead of counting events. */
    @Transactional
    public void recordStreak(Long studentId, int currentStreak) {
        for (Quest quest : questRepository.findByIsActiveTrue()) {
            if (quest.getAction() != Quest.QuestAction.MAINTAIN_STREAK) continue;
            QuestProgress progress = progressFor(studentId, quest);
            if (progress.isCompleted()) continue;
            setProgress(progress, currentStreak, quest.getTarget());
        }
    }

    private void setProgress(QuestProgress progress, int value, int target) {
        int newProgress = Math.min(value, target);
        progress.setProgress(newProgress);
        if (newProgress >= target) {
            progress.setCompleted(true);
            progress.setCompletedAt(LocalDateTime.now());
        }
        questProgressRepository.save(progress);
    }

    @Transactional
    public Map<String, Object> claimQuestReward(Long studentId, Long questId) {
        Quest quest = questRepository.findById(questId)
                .orElseThrow(() -> AppException.notFound("Quest not found"));

        LocalDateTime[] period = getPeriodBoundaries(quest.getType());

        QuestProgress progress = questProgressRepository
                .lockByStudentIdAndQuestIdAndPeriodStart(studentId, questId, period[0])
                .orElseThrow(() -> AppException.notFound("Quest progress not found"));

        if (!progress.isCompleted()) {
            throw AppException.badRequest("Quest is not completed yet");
        }
        if (progress.isClaimed()) {
            throw AppException.badRequest("Reward already claimed");
        }

        progress.setClaimed(true);
        progress.setClaimedAt(LocalDateTime.now());
        questProgressRepository.save(progress);

        Map<String, Object> reward = pointsService.addPoints(studentId, quest.getPoints(), quest.getCoins());

        Map<String, Object> result = new HashMap<>();
        result.put("quest", quest);
        result.put("progress", progress);
        result.put("reward", reward);
        return result;
    }
}
