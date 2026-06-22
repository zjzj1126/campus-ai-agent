import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.*;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class App extends Application {

    private final List<File> uploadedImages = new ArrayList<>();
    private final List<String> contentVariants = new ArrayList<>();

    private String description = "";
    private String selectedPlatform = "小红书";
    private String selectedTone = "校园口语风";
    private String selectedAudience = "学生党";
    private String sellingPoints = "";
    private String generatedContent = "";
    private boolean manualMode = false;

    private StackPane root;
    private VBox uploadView;
    private VBox styleView;
    private VBox resultView;

    private FlowPane imagePreviewBox;
    private TextArea descArea;
    private TextArea sellingPointArea;
    private TextArea manualDraftArea;
    private TextArea resultArea;
    private Label hashtagLabel;
    private Label statusLabel;
    private ComboBox<String> variantCombo;
    private Button generateBtn;

    @Override
    public void start(Stage primaryStage) {
        root = new StackPane();
        root.setStyle("-fx-background-color: #f8f9fa;");

        uploadView = createUploadView(primaryStage);
        styleView = createStyleView(primaryStage);
        resultView = createResultView(primaryStage);

        root.getChildren().add(uploadView);

        Scene scene = new Scene(root, 460, 820);
        primaryStage.setTitle("校旁种草AI");
        primaryStage.setScene(scene);
        primaryStage.show();
        refreshImagePreview();
    }

    private VBox createUploadView(Stage stage) {
        VBox vbox = createPage();
        Label title = pageTitle("校旁种草AI · 校园周边内容种草代运营工具");
        Label uploadLabel = sectionTitle("1. 上传素材");
        Label hint = hint("上传菜品/店铺照片，并补充商家卖点，AI 会生成更贴近校园场景的种草内容。");

        imagePreviewBox = new FlowPane(10, 10);
        imagePreviewBox.setAlignment(Pos.CENTER);
        imagePreviewBox.setPrefHeight(180);
        imagePreviewBox.setStyle("-fx-border-color: #dee2e6; -fx-border-radius: 8; -fx-padding: 12; -fx-background-color: white;");

        Button addImageBtn = new Button("添加相册图片");
        addImageBtn.setOnAction(e -> {
            stage.toFront();
            FileChooser fileChooser = new FileChooser();
            fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("图片文件", "*.png", "*.jpg", "*.jpeg", "*.webp"));
            File pictureDir = new File(System.getProperty("user.home"), "Pictures");
            fileChooser.setInitialDirectory(pictureDir.exists() ? pictureDir : new File(System.getProperty("user.home")));
            List<File> files = fileChooser.showOpenMultipleDialog(stage);
            if (files != null) {
                uploadedImages.addAll(files);
                refreshImagePreview();
            }
        });

        Button clearBtn = new Button("清空图片");
        clearBtn.setOnAction(e -> {
            uploadedImages.clear();
            refreshImagePreview();
        });

        HBox buttonBox = new HBox(10, addImageBtn, clearBtn);
        buttonBox.setAlignment(Pos.CENTER);

        descArea = new TextArea();
        descArea.setPromptText("例如：北门新开肥牛饭，15 元大碗，离宿舍近，下课可冲");
        descArea.setPrefRowCount(4);
        descArea.setWrapText(true);
        descArea.textProperty().addListener((obs, old, val) -> description = val);

        Button nextBtn = primaryButton("下一步：选择风格", "#007bff");
        nextBtn.setOnAction(e -> {
            if (description.trim().isEmpty()) {
                showAlert("请输入菜品或店铺描述");
                return;
            }
            if (uploadedImages.isEmpty()) {
                showAlert("请至少上传一张图片");
                return;
            }
            showView(styleView);
        });

        vbox.getChildren().addAll(title, uploadLabel, hint, imagePreviewBox, buttonBox, descArea, nextBtn);
        return vbox;
    }

    private void refreshImagePreview() {
        if (imagePreviewBox == null) {
            return;
        }
        imagePreviewBox.getChildren().clear();
        if (uploadedImages.isEmpty()) {
            Label placeholder = hint("暂无图片，建议上传 1-6 张菜品、门头、菜单或环境图");
            imagePreviewBox.getChildren().add(placeholder);
            return;
        }
        for (File file : uploadedImages) {
            VBox card = new VBox(6);
            card.setAlignment(Pos.CENTER);
            ImageView imageView = new ImageView(new Image(file.toURI().toString(), 92, 92, true, true));
            Label name = new Label(shortName(file.getName(), 12));
            name.setStyle("-fx-font-size: 11px; -fx-text-fill: #495057;");
            Button remove = new Button("移除");
            remove.setStyle("-fx-font-size: 11px;");
            remove.setOnAction(e -> {
                uploadedImages.remove(file);
                refreshImagePreview();
            });
            card.getChildren().addAll(imageView, name, remove);
            imagePreviewBox.getChildren().add(card);
        }
    }

    private VBox createStyleView(Stage stage) {
        VBox vbox = createPage();
        Label title = pageTitle("校旁种草AI · 校园周边内容种草代运营工具");
        Label styleLabel = sectionTitle("2. 选择风格");

        ToggleGroup platformGroup = new ToggleGroup();
        RadioButton rbXhs = platformRadio("小红书", platformGroup, true);
        RadioButton rbDzdp = platformRadio("大众点评", platformGroup, false);
        RadioButton rbDy = platformRadio("抖音短视频", platformGroup, false);
        HBox platformBox = new HBox(16, rbXhs, rbDzdp, rbDy);
        platformBox.setAlignment(Pos.CENTER);

        ComboBox<String> toneBox = new ComboBox<>();
        toneBox.getItems().addAll("校园口语风", "真实探店风", "性价比安利风", "短视频爆款风");
        toneBox.setValue(selectedTone);
        toneBox.valueProperty().addListener((obs, old, val) -> selectedTone = val);

        ComboBox<String> audienceBox = new ComboBox<>();
        audienceBox.getItems().addAll("学生党", "情侣约会", "社团聚餐", "考研/自习人群", "新生探校");
        audienceBox.setValue(selectedAudience);
        audienceBox.valueProperty().addListener((obs, old, val) -> selectedAudience = val);

        sellingPointArea = new TextArea();
        sellingPointArea.setPromptText("补充卖点：如人均价格、离哪个校门近、招牌菜、优惠、营业时间等");
        sellingPointArea.setPrefRowCount(3);
        sellingPointArea.setWrapText(true);
        sellingPointArea.textProperty().addListener((obs, old, val) -> sellingPoints = val);

        CheckBox manualCheck = new CheckBox("我想先手写草稿，再让 AI 润色");
        manualDraftArea = new TextArea();
        manualDraftArea.setPromptText("可选：粘贴你已有的文案/脚本，AI 会保留核心意思并优化表达");
        manualDraftArea.setPrefRowCount(4);
        manualDraftArea.setWrapText(true);
        manualDraftArea.setDisable(true);
        manualCheck.selectedProperty().addListener((obs, old, val) -> {
            manualMode = val;
            manualDraftArea.setDisable(!val);
        });

        statusLabel = hint("");
        generateBtn = primaryButton("立即生成 3 个方案", "#28a745");
        generateBtn.setOnAction(e -> {
            RadioButton selected = (RadioButton) platformGroup.getSelectedToggle();
            selectedPlatform = selected == null ? selectedPlatform : selected.getText();
            generateContent(false);
        });

        Button backBtn = new Button("返回上传");
        backBtn.setOnAction(e -> showView(uploadView));

        vbox.getChildren().addAll(title, styleLabel, hint("想发哪里？选择平台、语气和目标人群。"), platformBox,
                labeled("文案语气", toneBox), labeled("目标人群", audienceBox), sellingPointArea,
                manualCheck, manualDraftArea, generateBtn, statusLabel, backBtn);
        return vbox;
    }

    private VBox createResultView(Stage stage) {
        VBox vbox = createPage();
        Label title = pageTitle("校旁种草AI · 校园周边内容种草代运营工具");
        Label resultTitle = sectionTitle("3. 生成与下载");

        variantCombo = new ComboBox<>();
        variantCombo.setPrefWidth(240);
        variantCombo.setOnAction(e -> {
            int index = variantCombo.getSelectionModel().getSelectedIndex();
            if (index >= 0 && index < contentVariants.size()) {
                generatedContent = contentVariants.get(index);
                updateResultView();
            }
        });

        resultArea = new TextArea();
        resultArea.setWrapText(true);
        resultArea.setPrefRowCount(14);
        resultArea.setStyle("-fx-font-size: 14px;");
        resultArea.textProperty().addListener((obs, old, val) -> generatedContent = val);

        hashtagLabel = new Label();
        hashtagLabel.setWrapText(true);
        hashtagLabel.setStyle("-fx-text-fill: #007bff; -fx-font-size: 12px;");

        Button copyBtn = new Button("复制文案");
        copyBtn.setOnAction(e -> copyToClipboard(generatedContent));
        Button saveBtn = new Button("保存草稿");
        saveBtn.setOnAction(e -> {
            saveContentToFile();
            showAlert("已追加保存到用户目录 campus_ai_saved.txt");
        });
        Button regenBtn = new Button("重新生成");
        regenBtn.setOnAction(e -> generateContent(true));
        Button downloadBtn = primaryButton("下载完整素材包", "#007bff");
        downloadBtn.setOnAction(e -> downloadPackage(stage));
        Button backBtn = new Button("返回修改风格");
        backBtn.setOnAction(e -> showView(styleView));

        FlowPane btnBox = new FlowPane(10, 10, copyBtn, saveBtn, regenBtn, downloadBtn, backBtn);
        btnBox.setAlignment(Pos.CENTER);

        vbox.getChildren().addAll(title, resultTitle, labeled("方案选择", variantCombo), resultArea, hashtagLabel, btnBox);
        return vbox;
    }

    private void generateContent(boolean regenerate) {
        generateBtn.setDisable(true);
        statusLabel.setText(regenerate ? "正在重新生成，请稍候..." : "AI 正在生成 3 个方案，请稍候...");
        callDeepSeekAPI(description, selectedPlatform, result -> {
            contentVariants.clear();
            contentVariants.addAll(parseVariants(result));
            if (contentVariants.isEmpty()) {
                contentVariants.add(result);
            }
            generatedContent = contentVariants.get(0);
            variantCombo.getItems().setAll(buildVariantNames(contentVariants.size()));
            variantCombo.getSelectionModel().selectFirst();
            updateResultView();
            generateBtn.setDisable(false);
            statusLabel.setText("");
            showView(resultView);
        });
    }

    private void updateResultView() {
        if (resultArea == null) {
            return;
        }
        resultArea.setText(generatedContent);
        String tags = extractTags(generatedContent);
        hashtagLabel.setText(tags.isEmpty() ? "提示：可直接编辑上方文案后复制或下载。" : tags);
    }

    private void callDeepSeekAPI(String desc, String platform, Callback callback) {
        String apiKey = System.getenv("DEEPSEEK_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            Platform.runLater(() -> callback.onResult(generateMockContent(desc, platform)));
            return;
        }

        JSONObject payload = new JSONObject();
        payload.put("model", "deepseek-chat");
        payload.put("messages", new JSONArray()
                .put(new JSONObject().put("role", "system").put("content", "你是校园周边种草文案专家，擅长用学生语气生成可直接发布的文案、短视频脚本和标签。"))
                .put(new JSONObject().put("role", "user").put("content", buildPrompt(desc, platform))));
        payload.put("temperature", 0.85);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.deepseek.com/v1/chat/completions"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build();

        CompletableFuture.supplyAsync(() -> sendRequest(request))
                .thenAccept(result -> Platform.runLater(() -> callback.onResult(result)));
    }

    private String sendRequest(HttpRequest request) {
        try {
            HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                return generateMockContent(description, selectedPlatform) + "\n\n（线上接口返回异常，已使用本地备用内容。状态码：" + response.statusCode() + "）";
            }
            JSONObject json = new JSONObject(response.body());
            return json.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
        } catch (IOException | InterruptedException | RuntimeException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return generateMockContent(description, selectedPlatform) + "\n\n（网络暂不可用，已使用本地备用内容：" + e.getMessage() + "）";
        }
    }

    private String buildPrompt(String desc, String platform) {
        String manualDraft = manualDraftArea == null ? "" : manualDraftArea.getText().trim();
        String modeInstruction = manualMode && !manualDraft.isEmpty()
                ? "请基于这段用户草稿润色，不要丢失原意：" + manualDraft + "\n"
                : "请从零生成内容。\n";
        return modeInstruction
                + "素材描述：" + desc + "\n"
                + "补充卖点：" + (sellingPoints.isBlank() ? "未填写，请自行补足校园周边常见卖点" : sellingPoints) + "\n"
                + "发布平台：" + platform + "\n"
                + "文案语气：" + selectedTone + "\n"
                + "目标人群：" + selectedAudience + "\n"
                + "请输出 3 个不同方案，用“方案1：”“方案2：”“方案3：”分隔。每个方案包含标题、正文/脚本、行动号召和话题标签。";
    }

    private String generateMockContent(String desc, String platform) {
        String point = sellingPoints.isBlank() ? "人均友好、离校门近、下课就能冲" : sellingPoints;
        if ("抖音短视频".equals(platform)) {
            return "方案1：\n标题：下课 15 秒冲到的宝藏小店\n0-3s：门头和排队镜头，字幕“学校旁边又挖到一家！”\n3-10s：菜品特写，突出" + desc + "。\n10-20s：价格/位置/优惠信息：" + point + "。\n结尾：@饭搭子周末一起冲。\n#校园美食 #同城探店 #学生党\n\n"
                    + "方案2：\n标题：学生党平价干饭路线\n镜头：宿舍出发→店门口→招牌菜拉近→空盘收尾。\n字幕：这家主打" + desc + "，重点是" + point + "。\n#大学生活 #平价美食 #校园周边\n\n"
                    + "方案3：\n标题：别再只吃食堂了\n脚本：用第一人称试吃，先讲价格，再讲口味，最后给出适合人群：" + selectedAudience + "。\n#探店vlog #下课吃什么 #宝藏小店";
        }
        return "方案1：\n标题：" + selectedAudience + "快码住！学校旁边这家太会了\n正文：最近发现一家很适合下课冲的店，主打" + desc + "。亮点是" + point + "，整体是" + selectedTone + "，不想跑远又想吃点好的时候很合适。\n行动号召：收藏起来，下次和饭搭子一起去试试。\n#校园美食 #大学生探店 #校园周边\n\n"
                + "方案2：\n标题：人均友好也能吃得很满足\n正文：如果你是" + selectedAudience + "，这家可以放进常去清单。" + desc + "，再加上" + point + "，属于路过会想二刷的类型。\n行动号召：评论区交出你的校园宝藏店。\n#学生党美食 #平价探店 #下课吃什么\n\n"
                + "方案3：\n标题：今天不吃食堂，去学校旁边换换口味\n正文：这次种草的是" + desc + "。适合约饭、社团小聚，也适合一个人快速解决晚饭；卖点：" + point + "。\n行动号召：建议晚高峰前去，体验更好。\n#同城美食 #校园生活 #宝藏小店";
    }

    private List<String> parseVariants(String text) {
        String[] chunks = text.split("(?=方案[一二三123][:：])");
        List<String> variants = new ArrayList<>();
        for (String chunk : chunks) {
            if (!chunk.isBlank()) {
                variants.add(chunk.trim());
            }
        }
        return variants;
    }

    private List<String> buildVariantNames(int count) {
        List<String> names = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            names.add("方案 " + i);
        }
        return names;
    }

    private String extractTags(String content) {
        StringBuilder tags = new StringBuilder();
        for (String token : content.split("\\s+")) {
            if (token.startsWith("#")) {
                tags.append(token).append(" ");
            }
        }
        return tags.toString().trim();
    }

    private void saveContentToFile() {
        try (FileWriter fw = new FileWriter(new File(System.getProperty("user.home"), "campus_ai_saved.txt"), true)) {
            fw.write("\n[" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) + "] " + selectedPlatform + "\n");
            fw.write(generatedContent + "\n---\n");
        } catch (IOException e) {
            showAlert("保存失败：" + e.getMessage());
        }
    }

    private void downloadPackage(Stage stage) {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("选择下载目录");
        File dir = chooser.showDialog(stage);
        if (dir == null) {
            return;
        }
        Path packageDir = dir.toPath().resolve("校旁种草AI素材包_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")));
        try {
            Files.createDirectories(packageDir.resolve("images"));
            Files.writeString(packageDir.resolve("content.txt"), generatedContent);
            Files.writeString(packageDir.resolve("brief.txt"), "平台：" + selectedPlatform + "\n语气：" + selectedTone + "\n人群：" + selectedAudience + "\n描述：" + description + "\n卖点：" + sellingPoints + "\n");
            for (int i = 0; i < uploadedImages.size(); i++) {
                File source = uploadedImages.get(i);
                Files.copy(source.toPath(), packageDir.resolve("images").resolve((i + 1) + "_" + source.getName()), StandardCopyOption.REPLACE_EXISTING);
            }
            showAlert("下载完成：" + packageDir);
        } catch (IOException e) {
            showAlert("下载失败：" + e.getMessage());
        }
    }

    private void copyToClipboard(String text) {
        ClipboardContent content = new ClipboardContent();
        content.putString(text == null ? "" : text);
        Clipboard.getSystemClipboard().setContent(content);
        showAlert("文案已复制到剪贴板");
    }

    private void showView(VBox view) {
        root.getChildren().setAll(view);
    }

    private VBox createPage() {
        VBox vbox = new VBox(16);
        vbox.setPadding(new Insets(20));
        vbox.setAlignment(Pos.TOP_CENTER);
        return vbox;
    }

    private Label pageTitle(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
        return label;
    }

    private Label sectionTitle(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        return label;
    }

    private Label hint(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setStyle("-fx-font-size: 13px; -fx-text-fill: #6c757d;");
        return label;
    }

    private Button primaryButton(String text, String color) {
        Button button = new Button(text);
        button.setStyle("-fx-background-color: " + color + "; -fx-text-fill: white; -fx-font-size: 15px;");
        button.setPrefWidth(220);
        return button;
    }

    private RadioButton platformRadio(String text, ToggleGroup group, boolean selected) {
        RadioButton radioButton = new RadioButton(text);
        radioButton.setToggleGroup(group);
        radioButton.setSelected(selected);
        return radioButton;
    }

    private VBox labeled(String label, Control control) {
        Label title = new Label(label);
        title.setStyle("-fx-font-size: 13px; -fx-font-weight: bold;");
        VBox box = new VBox(6, title, control);
        box.setMaxWidth(360);
        return box;
    }

    private String shortName(String name, int maxLength) {
        if (name.length() <= maxLength) {
            return name;
        }
        return name.substring(0, maxLength - 3) + "...";
    }

    private void showAlert(String msg) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, msg);
        alert.showAndWait();
    }

    interface Callback {
        void onResult(String result);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
