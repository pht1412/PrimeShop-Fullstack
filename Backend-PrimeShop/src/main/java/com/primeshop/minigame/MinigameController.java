package com.primeshop.minigame;

import com.primeshop.voucher.Voucher;
import com.primeshop.voucher.VoucherService;
import org.springframework.security.core.Authentication;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/minigame")
public class MinigameController {
    @Autowired
    private VoucherService voucherService;
    @Autowired
    private MinigamePlayAttemptService playAttemptService;

    // Danh sách game cấu hình
    private static final List<GameInfo> GAME_LIST = List.of(
        new GameInfo("who_wants_to_be_millionaire", "Ai là triệu phú", "Trả lời đúng 5 câu hỏi để nhận voucher!", "💡"),
        new GameInfo("quiz", "Quiz nhanh", "Trả lời nhanh 3 câu hỏi, nhận voucher hấp dẫn!", "📝"),
        new GameInfo("lucky_wheel", "Vòng Quay May Mắn", "Quay là trúng! Voucher khủng đang chờ.", "🎡"),
        new GameInfo("tai_xiu", "Tài Xỉu Đại Chiến", "Dự đoán Tài hay Xỉu để nhận quà.", "🎲"),
        new GameInfo("memory_card", "Lật Hình Tìm Cặp", "Thử thách trí nhớ siêu phàm.", "🎴")
    );

    // Câu hỏi cho từng gameId
    private static final Map<String, List<Question>> GAME_QUESTIONS = Map.of(
        "who_wants_to_be_millionaire", List.of(
            new Question("Thủ đô của Việt Nam là gì?", List.of("Hà Nội", "Hải Phòng", "Đà Nẵng", "TP.HCM"), 0),
            new Question("2 + 2 = ?", List.of("3", "4", "5", "6"), 1),
            new Question("Màu cờ Việt Nam là?", List.of("Đỏ", "Xanh", "Vàng", "Trắng"), 0),
            new Question("Chữ cái đầu tiên trong bảng chữ cái?", List.of("A", "B", "C", "D"), 0),
            new Question("Sông nào dài nhất Việt Nam?", List.of("Sông Hồng", "Sông Mekong", "Sông Đà", "Sông Đồng Nai"), 1)
        ),
        "quiz", List.of(
            new Question("Trái đất quay quanh gì?", List.of("Mặt trời", "Mặt trăng", "Sao Hỏa", "Sao Kim"), 0),
            new Question("1 + 1 = ?", List.of("1", "2", "3", "4"), 1),
            new Question("Màu lá cây?", List.of("Xanh", "Đỏ", "Vàng", "Tím"), 0)
        ),
        "lucky_wheel", List.of(
            // Index: 0-10k, 1-20k, 2-Chúc may mắn, 3-50k, 4-Thêm lượt, 5-100k
            new Question("Vòng quay Voucher", List.of("Voucher 10k", "Voucher 20k", "Chúc may mắn", "Voucher 50k", "Thêm lượt", "Voucher 100k"), 0)
        ),
        "tai_xiu", List.of(
            new Question("Dự đoán tổng 3 viên xúc xắc", List.of("Tài (11-17)", "Xỉu (4-10)"), 0)
        ),
        "memory_card", List.of(
             new Question("Tìm các cặp hình giống nhau", List.of("🍎", "🍊", "🍇", "🍉", "🍌", "🍒"), 0)
        )
    );

    @GetMapping("/list")
    public ResponseEntity<?> getGameList() {
        List<Map<String, Object>> games = new ArrayList<>();
        for (GameInfo g : GAME_LIST) {
            games.add(Map.of(
                "gameId", g.getGameId(),
                "name", g.getName(),
                "description", g.getDescription(),
                "icon", g.getIcon()
            ));
        }
        return ResponseEntity.ok(Map.of("games", games));
    }

    @GetMapping("/questions")
    public ResponseEntity<?> getQuestions(@RequestParam String gameId) {
        List<Question> questions = GAME_QUESTIONS.get(gameId);
        if (questions == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Game không tồn tại!"));
        }
        List<Map<String, Object>> qList = new ArrayList<>();
        for (Question q : questions) {
            qList.add(Map.of(
                "question", q.getQuestion(),
                "options", q.getOptions()
            ));
        }
        return ResponseEntity.ok(Map.of("questions", qList));
    }

    @GetMapping("/attempts")
    public ResponseEntity<?> getPlayAttempts(
            @RequestParam String gameId,
            Authentication authentication) {
        if (!GAME_QUESTIONS.containsKey(gameId)) {
            return ResponseEntity.badRequest().body(Map.of("error", "Game không tồn tại!"));
        }
        MinigamePlayAttemptService.PlayLimit limit =
            playAttemptService.getPlayLimit(authentication.getName(), gameId);
        return ResponseEntity.ok(Map.of(
            "used", limit.used(),
            "remaining", limit.remaining()
        ));
    }

    @PostMapping("/play")
    public ResponseEntity<?> playMinigame(
            @RequestBody MinigameRequest request,
            @RequestParam String gameId,
            Authentication authentication) {
        List<Question> questions = GAME_QUESTIONS.get(gameId);
        if (questions == null) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Game không tồn tại!"));
        }

        if (("who_wants_to_be_millionaire".equals(gameId) || "quiz".equals(gameId))
                && (request.getAnswers() == null || request.getAnswers().size() != questions.size())) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Số lượng đáp án không hợp lệ!"
            ));
        }
        if ("tai_xiu".equals(gameId)
                && (request.getAnswers() == null || request.getAnswers().isEmpty()
                    || (request.getAnswers().get(0) != 0 && request.getAnswers().get(0) != 1))) {
            return ResponseEntity.badRequest().body(Map.of(
                "success", false,
                "message", "Vui lòng chọn Tài hoặc Xỉu!"
            ));
        }

        MinigamePlayAttemptService.PlayLimit playLimit =
            playAttemptService.consumeAttempt(authentication.getName(), gameId);
        if (!playLimit.allowed()) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(
                playResponse(false, "Bạn đã sử dụng hết 2 lượt chơi trò này.", playLimit, Map.of())
            );
        }

        Map<String, Object> extraData = new HashMap<>();

        switch (gameId) {
            case "who_wants_to_be_millionaire":
            case "quiz": {
                boolean allCorrect = true;
                for (int i = 0; i < questions.size(); i++) {
                    if (!Objects.equals(request.getAnswers().get(i), questions.get(i).getCorrectIndex())) {
                        allCorrect = false;
                        break;
                    }
                }

                if (!allCorrect) {
                    return ResponseEntity.ok(playResponse(
                        false,
                        "Rất tiếc! Bạn chưa trả lời đúng hết!",
                        playLimit,
                        Map.of()
                    ));
                }
                break;
            }
            case "tai_xiu": {
                int userChoice = request.getAnswers().get(0);
                Random r = new Random();

                int d1 = r.nextInt(6) + 1;
                int d2 = r.nextInt(6) + 1;
                int d3 = r.nextInt(6) + 1;
                int sum = d1 + d2 + d3;

                extraData.put("dice", List.of(d1, d2, d3));
                extraData.put("sum", sum);

                boolean isTai = sum >= 11 && sum <= 17;
                boolean isXiu = sum >= 4 && sum <= 10;

                boolean userWin = (userChoice == 0 && isTai) || (userChoice == 1 && isXiu);

                String resultText = "Kết quả: " + d1 + "-" + d2 + "-" + d3 + " (Tổng " + sum + ")";
                String choiceText = (userChoice == 0 ? "Tài" : "Xỉu");

                if (!userWin) {
                    return ResponseEntity.ok(playResponse(
                        false,
                        resultText + ". Bạn chọn " + choiceText + " — Bạn thua! Hãy thử lại nhé.",
                        playLimit,
                        extraData
                    ));
                }

                break;
            }
            case "lucky_wheel": {
                int roll = new Random().nextInt(100);
                int resultIndex;

                if (roll < 50) resultIndex = 2;
                else if (roll < 70) resultIndex = 4;
                else if (roll < 85) resultIndex = 0;
                else if (roll < 95) resultIndex = 1;
                else if (roll < 99) resultIndex = 3;
                else resultIndex = 5;

                if (resultIndex == 2) {
                    return ResponseEntity.ok(playResponse(
                        false, "Chúc may mắn lần sau!", playLimit, Map.of()
                    ));
                }
                if (resultIndex == 4) {
                    return ResponseEntity.ok(playResponse(
                        false, "Bạn nhận được thêm lượt!", playLimit, Map.of()
                    ));
                }
                break;
            }
            case "memory_card": {
                boolean win = new Random().nextBoolean();
                if (!win) {
                    return ResponseEntity.ok(playResponse(
                        false,
                        "Bạn chưa tìm đúng cặp hình! Hãy thử lại nhé!",
                        playLimit,
                        Map.of()
                    ));
                }
                break;
            }

            default:
                return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Game không hỗ trợ!"));
        }

        try {
            Voucher voucher = voucherService.createMinigameVoucherForUser(playLimit.userId());
            Map<String, Object> response = playResponse(
                true,
                "Chúc mừng! Bạn đã chiến thắng!",
                playLimit,
                extraData
            );
            response.put("voucher", voucher);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.ok(playResponse(
                false,
                "Bạn đã thắng nhưng hệ thống lỗi khi tạo voucher. Vui lòng liên hệ Admin!",
                playLimit,
                extraData
            ));
        }
    }

    private Map<String, Object> playResponse(
            boolean success,
            String message,
            MinigamePlayAttemptService.PlayLimit playLimit,
            Map<String, Object> details) {
        Map<String, Object> response = new HashMap<>(details);
        response.put("success", success);
        response.put("message", message);
        response.put("attemptsUsed", playLimit.used());
        response.put("attemptsRemaining", playLimit.remaining());
        return response;
    }

    // DTOs
    public static class MinigameRequest {
        private List<Integer> answers;
        private Long userId;
        public List<Integer> getAnswers() { return answers; }
        public void setAnswers(List<Integer> answers) { this.answers = answers; }
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
    }
    public static class Question {
        private String question;
        private List<String> options;
        private int correctIndex;
        public Question(String question, List<String> options, int correctIndex) {
            this.question = question;
            this.options = options;
            this.correctIndex = correctIndex;
        }
        public String getQuestion() { return question; }
        public List<String> getOptions() { return options; }
        public int getCorrectIndex() { return correctIndex; }
    }
    public static class GameInfo {
        private String gameId;
        private String name;
        private String description;
        private String icon;
        public GameInfo(String gameId, String name, String description, String icon) {
            this.gameId = gameId;
            this.name = name;
            this.description = description;
            this.icon = icon;
        }
        public String getGameId() { return gameId; }
        public String getName() { return name; }
        public String getDescription() { return description; }
        public String getIcon() { return icon; }
    }
}