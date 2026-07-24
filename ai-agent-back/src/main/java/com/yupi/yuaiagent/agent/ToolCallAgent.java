package com.yupi.yuaiagent.agent;

import java.util.List;
import java.util.stream.Collectors;

import cn.hutool.core.collection.CollUtil;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.yupi.yuaiagent.agent.model.AgentState;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.tool.ToolCallback;

@Slf4j
@Data
@EqualsAndHashCode(callSuper = true)
public class ToolCallAgent extends ReActAgent {
    //获取可以调用的工具的列表
    private ToolCallback[] availableTools;
    //保存工具调用响应
    private ChatResponse toolCallChatResponse;

    //工具调用管理者
    /**
     * ToolCallingManager 在 Spring AI 框架中扮演着 “工具调用的总指挥” 的角色。它的核心职责是接管并执行由 AI 模型发起的工具调用请求
     */
    private final ToolCallingManager toolCallingManager;
    //选项设置，能设置成自主调用工具
    private final ChatOptions chatOptions;

    public ToolCallAgent(ToolCallback[] availableTools) {
        super();
        //有参构造 传入可用工具列表
        this.availableTools = availableTools;
        this.toolCallingManager = ToolCallingManager.builder().build();
        //这里由于阿里云灵积的模型比较特殊 需要采用不同的编写方式
        this.chatOptions = DashScopeChatOptions.builder()
                //这里true是自主调用工具的意思
                .withProxyToolCalls(true)
                .build();
    }

    @Override
    public boolean think(){
        /**
         * 检验提示词 拼接提示词
         */
        //这里如果下一步的提示词不为空, 就要创建新的userMessage 然后存入该方法的messageList中
        if(getNextStepPrompt() != null && !getNextStepPrompt().isEmpty()){
            UserMessage userMessage = new UserMessage(getNextStepPrompt());
            getMessageList().add(userMessage);
        }
        //这里要定义变量 只是get能取到父类的方法
        List<Message> messageList = getMessageList();
        //需要用prompt变量，才能传入设定
        Prompt prompt = new Prompt(messageList, chatOptions);

        /**
         * 调用ai大模型 获取需要调用的工具列表
         */
        try{
            ChatResponse chatResponse = getChatClient().prompt(prompt)
                    .system(getSystemPrompt())
                    .tools(availableTools)
                    .call()
                    .chatResponse();
            this.toolCallChatResponse = chatResponse;
            //响应得到的内容 提取出来传入助手消息
            AssistantMessage assistantMessage = chatResponse.getResult().getOutput();
            //ai思考结果 调用哪些工具 可以在日志打印测试
            String result = assistantMessage.getText();
            log.info(getName() + "的思考：" + result);

            //获取ai调用了哪些工具 先获取toolCallList 日志这里输出选择了几个工具 比较简单
            List<AssistantMessage.ToolCall> toolCallList = assistantMessage.getToolCalls();
            log.info(getName() + "选择了：" + toolCallList.size() + "个工具");

            //获取更多调用工具信息输出到控制台
            String toolCallInfo = toolCallList.stream()
                    .map(toolCall -> String.format("工具名称：%s, 参数：%s", toolCall.name(), toolCall.arguments()))
                    .collect(Collectors.joining("\n"));
            log.info(toolCallInfo);

            //不调用工具时，把助手消息传入消息列表
            //调用工具时，有工具调用者传入助手消息
            if(toolCallList.isEmpty()){
                //把助手消息添加到上下文中
                getMessageList().add(assistantMessage);
                //返回false不调用工具
                return false;
            }
            else{
                return true;
            }
        }
        catch (Exception e){
            log.error(getName() + "的思考过程出现问题：" + e.getMessage());
            // 已回退失败计数/反馈版：改回原实现
            getMessageList().add(new AssistantMessage("处理时遇到错误" + e.getMessage()));
            // 回退版（保留参考）：
            // String feedback = "思考阶段调用模型失败。错误原因：" + e.getMessage();
            // getMessageList().add(new UserMessage(feedback));
            // recordFailure();
            return false;
        }
    }

    @Override
    public String act(){
        // 已回退：失败计数/失败反馈机制因 isToolResultFailure 用关键词猜测工具成败，
        // 对返回网页正文的 scrapeWebPage 等工具会把正常结果误判为失败，污染上下文导致模型退缩空转。
        // 现恢复原实现，回退版保留在方法末尾注释中供参考。
        //思考后没有调用工具的情况
        if(!toolCallChatResponse.hasToolCalls()){
            return "没有工具调用";
        }
        //思考后调用工具
        //FIXME 每一步都要获取新的MessageList 所以要在内部获取
        Prompt prompt = new Prompt(getMessageList(), chatOptions);
        //管理器的方法 处理工具调用
        ToolExecutionResult toolExecutionResult = toolCallingManager.executeToolCalls(prompt, toolCallChatResponse);
        //把返回结果记录进消息上下文
        //这里有方法可以直接获取助手消息和处理结果 也就是conversationHistory
        setMessageList(toolExecutionResult.conversationHistory());
        //当前工具调用结果是这个History的最后一条
        ToolResponseMessage toolResponseMessage = (ToolResponseMessage) CollUtil.getLast(toolExecutionResult.conversationHistory());

        //判断是否有终止工具
        boolean terminalToolCalled = toolResponseMessage.getResponses().stream()
                //这里比对的是方法名
                .anyMatch(response -> response.name().equals("doTerminate"));
        if(terminalToolCalled){
            setState(AgentState.FINISHED);
        }
        //拼装结果
        String result = toolResponseMessage.getResponses().stream()
                .map(response -> "工具" + response.name() + "完成了它的任务！ 结果：" + response.responseData())
                .collect(Collectors.joining("\n"));

        return result;

        /* ===== 已回退的失败计数/反馈版实现（保留供参考，因 isToolResultFailure 误判被回退）=====
        //思考后没有调用工具的情况
        if(!toolCallChatResponse.hasToolCalls()){
            return "没有工具调用";
        }

        // 失败点 3：executeToolCalls 单独 try-catch，避免异常裸抛到 step() 导致失败记录不进上下文
        Prompt prompt = new Prompt(getMessageList(), chatOptions);
        ToolExecutionResult toolExecutionResult;
        try {
            //管理器的方法 处理工具调用
            toolExecutionResult = toolCallingManager.executeToolCalls(prompt, toolCallChatResponse);
        } catch (Exception e) {
            log.error(getName() + "的工具执行阶段出错：" + e.getMessage());
            String feedback = "工具执行阶段发生异常。错误原因：" + e.getMessage();
            getMessageList().add(new UserMessage(feedback));
            recordFailure();
            return "工具执行失败：" + e.getMessage();
        }

        setMessageList(toolExecutionResult.conversationHistory());
        ToolResponseMessage toolResponseMessage = (ToolResponseMessage) CollUtil.getLast(toolExecutionResult.conversationHistory());

        boolean terminalToolCalled = toolResponseMessage.getResponses().stream()
                .anyMatch(response -> response.name().equals("doTerminate"));
        if(terminalToolCalled){
            setState(AgentState.FINISHED);
        }

        // 失败点 2：用关键词判断工具是否失败（有缺陷，会误判网页正文）
        boolean anyFailed = false;
        StringBuilder resultBuilder = new StringBuilder();
        for (var response : toolResponseMessage.getResponses()) {
            String data = response.responseData();
            if (isToolResultFailure(data)) {
                anyFailed = true;
                resultBuilder.append("工具" + response.name() + "执行未成功，结果：" + data + "\n");
            } else {
                resultBuilder.append("工具" + response.name() + "完成了它的任务！ 结果：" + data + "\n");
            }
        }
        if (anyFailed) {
            recordFailure();
        } else {
            recordSuccess();
        }
        return resultBuilder.toString().trim();

        // 已回退的启发式失败判断
        // protected boolean isToolResultFailure(String data) {
        //     if (data == null || data.isBlank()) return true;
        //     String lower = data.toLowerCase();
        //     return lower.contains("error") || lower.contains("exception") || lower.contains("failed")
        //             || lower.contains("失败") || lower.contains("错误") || lower.contains("异常");
        // }
        ===== 回退版结束 ===== */
    }


}
