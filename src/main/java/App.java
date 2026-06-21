import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.json.JSONObject;

import java.io.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class App extends Application {

    // 全局状态
    private List<File> uploadedImages = new ArrayList<>();
    private String description = "";
    private String selectedPlatform = "小红书"; // 默认
    private String generatedContent = "";

    // 界面组件（跨场景需要引用）
    private StackPane root;
    private VBox uploadView;
    private VBox styleView;
    private VBox resultView;

    // 图片预览容器
    private HBox imagePreviewBox;

    @Override
    public void start(Stage primaryStage) {
        root = new StackPane();
        root.setStyle("-fx-background-color: #f8f9fa;");

        // 创建三个视图
        uploadView = createUploadView(primaryStage);
        styleView = createStyleView(primaryStage);
        resultView = createResultView(primaryStage);

        // 默认显示上传视图
        root.getChildren().add(uploadView);

        Scene scene = new Scene(root, 420, 780); // 类似手机尺寸
        primaryStage.setTitle("校旁种草AI");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    // ---------- 上传素材视图 ----------
    private VBox createUploadView(Stage stage) {
        VBox vbox = new VBox(20);
        vbox.setPadding(new Insets(20));
        vbox.setAlignment(Pos.TOP_CENTER);

        Label title = new Label("校旁种草AI · 校园周边内容种草代运营工具");
        title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");

        Label uploadLabel = new Label("上传素材");
        uploadLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        Label hint = new Label("上传你的菜品/店铺照片");
        hint.setStyle("-fx-font-size: 14px; -fx-text-fill: #6c757d;");

        // 图片预览区
        imagePreviewBox = new HBox(10);
        imagePreviewBox.setAlignment(Pos.CENTER);
        imagePreviewBox.setPrefHeight(150);
        imagePreviewBox.setStyle("-fx-border-color: #dee2e6; -fx-border-radius: 8; -fx-padding: 10;");

        // ======== 修改开始 ========
        Button addImageBtn = new Button("添加相册图片");
        addImageBtn.setOnAction(e -> {
            // 强制窗口前置，避免对话框被遮挡
            stage.toFront();
            FileChooser fileChooser = new FileChooser();
            fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg"));
            // 设置初始目录为系统的“图片”文件夹（若不存在则使用用户目录）
            File pictureDir = new File(System.getProperty("user.home") + "/Pictures");
            if (pictureDir.exists()) {
                fileChooser.setInitialDirectory(pictureDir);
            } else {
                fileChooser.setInitialDirectory(new File(System.getProperty("user.home")));
            }
            List<File> files = fileChooser.showOpenMultipleDialog(stage);
            if (files != null) {
                uploadedImages.addAll(files);
                refreshImagePreview();
            }
        });
        // ======== 修改结束 ========

        Button deleteBtn = new Button("删除当前图片");
        deleteBtn.setOnAction(e -> {
            if (!uploadedImages.isEmpty()) {
                uploadedImages.remove(uploadedImages.size() - 1);
                refreshImagePreview();
            }
        });

        HBox buttonBox = new HBox(10, addImageBtn, deleteBtn);
        buttonBox.setAlignment(Pos.CENTER);

        // 输入框
        TextArea descArea = new TextArea();
        descArea.setPromptText("简单写两句~比如北门新开肥牛饭，平价大碗");
        descArea.setPrefRowCount(3);
        descArea.setWrapText(true);
        descArea.textProperty().addListener((obs, old, val) -> description = val);

        Button nextBtn = new Button("下一步");
        nextBtn.setStyle("-fx-background-color: #007bff; -fx-text-fill: white; -fx-font-size: 16px;");
        nextBtn.setPrefWidth(200);
        nextBtn.setOnAction(e -> {
            if (description.trim().isEmpty()) {
                showAlert("请输入菜品描述");
                return;
            }
            if (uploadedImages.isEmpty()) {
                showAlert("请至少上传一张图片");
                return;
            }
            // 切换到风格选择
            root.getChildren().clear();
            root.getChildren().add(styleView);
        });

        vbox.getChildren().addAll(title, uploadLabel, hint, imagePreviewBox, buttonBox, descArea, nextBtn);
        return vbox;
    }

    private void refreshImagePreview() {
        imagePreviewBox.getChildren().clear();
        int count = 0;
        for (File f : uploadedImages) {
            if (count >= 4) break;
            try {
                Image img = new Image(f.toURI().toString(), 80, 80, true, true);
                ImageView iv = new ImageView(img);
                imagePreviewBox.getChildren().add(iv);
                count++;
            } catch (Exception e) {
                // 忽略
            }
        }
        if (uploadedImages.isEmpty()) {
            Label placeholder = new Label("暂无图片");
            placeholder.setStyle("-fx-text-fill: #adb5bd;");
            imagePreviewBox.getChildren().add(placeholder);
        }
    }

    // ---------- 选择风格视图 ----------
    private VBox createStyleView(Stage stage) {
        VBox vbox = new VBox(20);
        vbox.setPadding(new Insets(20));
        vbox.setAlignment(Pos.TOP_CENTER);

        Label title = new Label("校秀种草AI · 校园周边内容种草代运营工具");
        title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");

        Label styleLabel = new Label("选择宣传风格");
        styleLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        Label subLabel = new Label("想发哪里？");
        subLabel.setStyle("-fx-font-size: 14px; -fx-text-fill: #6c757d;");

        // 平台按钮
        ToggleGroup group = new ToggleGroup();
        RadioButton rbXHS = new RadioButton("小红书");
        rbXHS.setToggleGroup(group);
        rbXHS.setSelected(true);
        RadioButton rbDZDP = new RadioButton("大众点评");
        rbDZDP.setToggleGroup(group);
        RadioButton rbDY = new RadioButton("抖音短视频");
        rbDY.setToggleGroup(group);

        HBox platformBox = new HBox(20, rbXHS, rbDZDP, rbDY);
        platformBox.setAlignment(Pos.CENTER);

        // 新增平台（模拟）
        Label newPlatform = new Label("新增平台");
        newPlatform.setStyle("-fx-text-fill: #007bff; -fx-underline: true;");
        newPlatform.setOnMouseClicked(e -> showAlert("暂未开放，敬请期待"));

        // 其他选项（原型中有“自主编辑文案脚本”和“AI模型辅助编辑脚本”）
        CheckBox ckManual = new CheckBox("自主编辑文案脚本");
        CheckBox ckAI = new CheckBox("AI模型辅助编辑脚本");
        ckAI.setSelected(true);

        // 生成按钮
        Button generateBtn = new Button("立即生成内容");
        generateBtn.setStyle("-fx-background-color: #28a745; -fx-text-fill: white; -fx-font-size: 16px;");
        generateBtn.setPrefWidth(200);
        generateBtn.setOnAction(e -> {
            // 获取选中的平台
            RadioButton selected = (RadioButton) group.getSelectedToggle();
            if (selected != null) {
                selectedPlatform = selected.getText();
            }
            // 调用 AI
            callDeepSeekAPI(description, selectedPlatform, result -> {
                generatedContent = result;
                // 切换到结果视图
                root.getChildren().clear();
                root.getChildren().add(resultView);
                // 更新结果视图内容
                updateResultView();
            });
        });

        vbox.getChildren().addAll(title, styleLabel, subLabel, platformBox, newPlatform,
                new Label(" "), ckManual, ckAI, generateBtn);
        return vbox;
    }

    // ---------- 生成结果视图 ----------
    private VBox resultViewInstance;
    private TextArea resultArea;
    private Label hashtagLabel;

    private VBox createResultView(Stage stage) {
        VBox vbox = new VBox(15);
        vbox.setPadding(new Insets(20));
        vbox.setAlignment(Pos.TOP_CENTER);

        Label title = new Label("校旁种草AI · 校园周边内容种草代运营工具");
        title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");

        Label resultTitle = new Label("已为你生成以下内容");
        resultTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        // 结果显示区（文案）
        resultArea = new TextArea();
        resultArea.setWrapText(true);
        resultArea.setPrefRowCount(10);
        resultArea.setEditable(false);
        resultArea.setStyle("-fx-font-size: 14px;");

        // 标签显示
        hashtagLabel = new Label();
        hashtagLabel.setStyle("-fx-text-fill: #007bff; -fx-font-size: 12px;");

        // 左滑/右滑提示（模拟）
        Label swipeHint = new Label("左滑/右滑（示例）");
        swipeHint.setStyle("-fx-text-fill: #adb5bd; -fx-font-size: 12px;");

        // 按钮行
        Button confirmBtn = new Button("确认选择");
        confirmBtn.setStyle("-fx-background-color: #007bff; -fx-text-fill: white;");
        Button regenBtn = new Button("重新生成");
        regenBtn.setStyle("-fx-background-color: #ffc107; -fx-text-fill: black;");
        Button shareBtn = new Button("分享");
        Button downloadBtn = new Button("下载");
        Button backBtn = new Button("返回");

        HBox btnBox = new HBox(10, confirmBtn, regenBtn, shareBtn, downloadBtn, backBtn);
        btnBox.setAlignment(Pos.CENTER);

        confirmBtn.setOnAction(e -> {
            // 保存到文件或提示
            saveContentToFile();
            showAlert("内容已保存！");
        });
        regenBtn.setOnAction(e -> {
            // 重新调用生成
            callDeepSeekAPI(description, selectedPlatform, result -> {
                generatedContent = result;
                updateResultView();
            });
        });
        shareBtn.setOnAction(e -> showAlert("分享功能暂未开放"));
        downloadBtn.setOnAction(e -> downloadContent());
        backBtn.setOnAction(e -> {
            root.getChildren().clear();
            root.getChildren().add(uploadView);
        });

        vbox.getChildren().addAll(title, resultTitle, resultArea, hashtagLabel, swipeHint, btnBox);
        resultViewInstance = vbox;
        return vbox;
    }

    private void updateResultView() {
        if (resultArea != null) {
            // 解析内容，假设生成内容包含文案和标签（用“#”分隔）
            String[] parts = generatedContent.split("(?=#)");
            String text = parts.length > 0 ? parts[0] : generatedContent;
            String tags = parts.length > 1 ? generatedContent.substring(text.length()) : "";
            resultArea.setText(text);
            hashtagLabel.setText(tags);
        }
    }

    // ---------- DeepSeek API 调用 ----------
    private void callDeepSeekAPI(String description, String platform, Callback callback) {
        // 读取环境变量 DEEPSEEK_API_KEY
        String apiKey = System.getenv("DEEPSEEK_API_KEY");
        if (apiKey == null || apiKey.isEmpty()) {
            // 模拟数据（若无API Key）
            String mock = generateMockContent(description, platform);
            callback.onResult(mock);
            return;
        }

        String prompt = buildPrompt(description, platform);
        String apiUrl = "https://api.deepseek.com/v1/chat/completions";

        // 构建请求 JSON
        JSONObject payload = new JSONObject();
        payload.put("model", "deepseek-chat");
        payload.put("messages", new org.json.JSONArray()
                .put(new JSONObject().put("role", "system").put("content", "你是校园周边种草文案专家，擅长用学生语气生成吸引人的文案和标签。"))
                .put(new JSONObject().put("role", "user").put("content", prompt))
        );
        payload.put("temperature", 0.8);

        HttpClient client = HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(apiUrl))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build();

        CompletableFuture.supplyAsync(() -> {
            try {
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                JSONObject json = new JSONObject(response.body());
                String content = json.getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content");
                return content;
            } catch (Exception e) {
                e.printStackTrace();
                return "生成失败：" + e.getMessage();
            }
        }).thenAccept(result -> {
            // 在 JavaFX 线程更新 UI
            javafx.application.Platform.runLater(() -> callback.onResult(result));
        });
    }

    private String buildPrompt(String desc, String platform) {
        String platformMap = switch (platform) {
            case "小红书" -> "小红书平台，风格活泼、使用emoji，包含#校园美食等标签，字数100左右。";
            case "大众点评" -> "大众点评平台，风格实用，强调性价比、位置、服务，适合学生党。";
            case "抖音短视频" -> "抖音短视频脚本，分镜描述（0-3秒、3-10秒、10-15秒），包含画面和字幕建议。";
            default -> "通用种草文案。";
        };
        return "根据以下菜品描述：" + desc + "，生成" + platformMap + "。直接输出文案内容，结尾附上相关话题标签（以#开头）。";
    }

    // Mock 数据（当没有 API Key 时使用）
    private String generateMockContent(String desc, String platform) {
        return switch (platform) {
            case "小红书" -> "北门新店人均15+铁板肥牛饭香晕我！\n谁还没冲学校北门新开的铁板肥牛饭！！平价大碗到感动哭学生党闭眼冲！肥牛给的巨多！铺满整整一层！\n#校园美食 #大学美食 #铁板肥牛饭 #平价美食 #学生党美食 #干饭人 #北门美食 #新店探店";
            case "大众点评" -> "这家铁板肥牛饭真是学生党的福音！人均15元吃到撑，肥牛量足，米饭和汤无限续。位置在北门对面，很好找。老板热情，还会关心考试季加油。推荐给所有同学！";
            case "抖音短视频" -> "0-3s：铁板滋滋特写+字幕“馋哭了”\n3-10s：堆满肥牛的镜头，配上“肉食者天堂”\n10-15s：展示店铺位置，加上定位贴纸，结尾老板微笑出镜。";
            default -> "这道菜很美味，推荐大家来尝！";
        };
    }

    // ---------- 辅助方法 ----------
    private void showAlert(String msg) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, msg);
        alert.showAndWait();
    }

    private void saveContentToFile() {
        // 保存到用户目录下的 campus_ai_saved.txt
        try (FileWriter fw = new FileWriter(System.getProperty("user.home") + "/campus_ai_saved.txt", true)) {
            fw.write(generatedContent + "\n---\n");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void downloadContent() {
        FileChooser chooser = new FileChooser();
        chooser.setInitialFileName("种草文案.txt");
        File file = chooser.showSaveDialog(null);
        if (file != null) {
            try (FileWriter fw = new FileWriter(file)) {
                fw.write(generatedContent);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    interface Callback {
        void onResult(String result);
    }

    public static void main(String[] args) {
        launch(args);
    }
}