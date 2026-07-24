package com.yupi.yuaiagent.agent;

import com.yupi.yuaiagent.agent.model.AgentState;
import io.reactivex.Completable;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * 抽象类，管理状态和切换流程
 * 每一步的具体流程step由子类实现
 */
@Data
@Slf4j
public abstract class BaseAgent {
    //核心属性 智能体名
    private String name;
    //预设prompt 系统和next
    private String systemPrompt;
    private String nextStepPrompt;
    //初始化状态：空闲
    private AgentState state = AgentState.IDLE;

    //执行次数控制 从0计数 最大步数为10
    private int currentStep = 0;
    private int maxSteps = 10;

    // 已回退：连续失败计数机制因依赖工具结果的关键词判断（isToolResultFailure）误判成功为失败，
    // 反而污染上下文导致模型退缩空转，故整体回退。保留代码供参考。
    // //连续失败计数：工具调用连续失败达到阈值时，判定为无效循环并收尾终止
    // //成功一次即清零，只有"连续"失败才累加，从而允许偶发失败重试
    // private int consecutiveFailures = 0;
    // //连续失败阈值，超过则终止（YuManus 可按需覆盖）
    // private int maxConsecutiveFailures = 3;
    //
    // /**
    //  * 记录一次工具调用失败：连续失败计数 +1
    //  * 达到阈值时置为 FINISHED（可预期的正常收尾，走 FINISHED 而非 ERROR，
    //  * 以便正常输出已有的中间结果）
    //  * @return true 表示已达到阈值需要终止
    //  */
    // protected boolean recordFailure() {
    //     consecutiveFailures++;
    //     log.warn("连续失败次数：" + consecutiveFailures + " / " + maxConsecutiveFailures);
    //     if (consecutiveFailures >= maxConsecutiveFailures) {
    //         state = AgentState.FINISHED;
    //         log.error("连续失败达到上限（" + maxConsecutiveFailures + "），终止执行");
    //         return true;
    //     }
    //     return false;
    // }
    //
    // /**
    //  * 记录一次成功：连续失败计数清零
    //  */
    // protected void recordSuccess() {
    //     consecutiveFailures = 0;
    // }

    //大模型Client
    private ChatClient chatClient;

    //自主维护上下文
    private List<Message> messageList = new ArrayList<>();

    //SSE 是否已完成标志：emitter 因正常完成/超时/客户端断开而 complete 后置 true，
    //后台循环据此立刻停止 send，避免 "ResponseBodyEmitter has already completed" 异常
    private final java.util.concurrent.atomic.AtomicBoolean sseCompleted = new java.util.concurrent.atomic.AtomicBoolean(false);

    /**
     * 运行代理
     * @param userPrompt 用户提示词
     * @return 返回的是输出结果
     */
    public String run(String userPrompt){
        //1.基础校验 状态必须是空闲才能启用这个方法
        if(this.state != AgentState.IDLE){
            throw new RuntimeException("Cannot run agent from this state:" + this.state);
        }
        if(userPrompt == null){
            throw new RuntimeException("Cannot run agent with empty user prompt");
        }

        //2. 更改状态，记录上下文，初始化结果列表
        state = AgentState.RUNNING;
        messageList.add(new UserMessage(userPrompt));
        List<String> results = new ArrayList<>();

        //循环执行操作
        try{
            //达到上限或者达成FINISHED条件 终止循环
            for(int i = 0;i < maxSteps && this.state != AgentState.FINISHED ;i++){
                int stepNumber = i + 1;
                currentStep = stepNumber;
                log.info("Executing step " + stepNumber + " of " + maxSteps);
                //执行单步 单独实现
                String stepResult = step();
                String result = "Step" + stepNumber + ":" + stepResult;
                results.add(result);
            }
            //检查是否超过限制 达到上限时循环结束 则强制得到FINISHED状态
            //其他地方也能得到FINISHED状态
            if(currentStep >= maxSteps){
                state = AgentState.FINISHED;
                results.add("Terminated: Reached max steps:" + maxSteps);
            }
            //分行输出
            return String.join("\n", results);
        }
        catch(Exception e){
            state = AgentState.ERROR;
            log.error("Error executing agent", e);
            return "执行错误" + e.getMessage();
        }
        finally{
            //清理
            this.cleanup();

        }
    }

    public abstract String step();

    /**
     * 默认为空 子类可以重写
     */
    protected void cleanup(){
    }

    /**
     * 流式运行智能体
     * @param userPrompt
     * @return
     */
    public SseEmitter runStream(String userPrompt){
        //FIXME 流相关 定义sse emitter和超时时间
        //加异步方法 最后返回sseEmitter
        SseEmitter sseEmitter = new SseEmitter(300000L ); //5分钟超时
        CompletableFuture.runAsync(() -> {
            //1.基础校验 状态必须是空闲才能启用这个方法
            try{
                if(this.state != AgentState.IDLE){
                    sseEmitter.send("错误：无法从当前状态运行代理：" + this.state);
                    sseCompleted.set(true);
                    sseEmitter.complete();
                    //throw new RuntimeException("Cannot run agent from this state:" + this.state);
                    return;
                }
                if(userPrompt == null){
                    sseEmitter.send("不能使用空提示词运行代理");
                    sseCompleted.set(true);
                    sseEmitter.complete();
                    //throw new RuntimeException("Cannot run agent with empty user prompt");
                    return;
                }
            }
            catch(Exception e){
                sseCompleted.set(true);
                sseEmitter.completeWithError(e);
            }


            //2. 更改状态，记录上下文，初始化结果列表
            state = AgentState.RUNNING;
            messageList.add(new UserMessage(userPrompt));
            List<String> results = new ArrayList<>();

            //循环执行操作
            try{
                //原实现：循环条件不含 sseCompleted，send 前也不检查，emitter 提前完成后仍 send 会抛异常
                //达到上限或者达成FINISHED条件 终止循环
                // for(int i = 0;i < maxSteps && this.state != AgentState.FINISHED ;i++){
                //     int stepNumber = i + 1;
                //     currentStep = stepNumber;
                //     log.info("Executing step " + stepNumber + " of " + maxSteps);
                //     //执行单步 单独实现
                //     String stepResult = step();
                //     String result = "Step" + stepNumber + ":" + stepResult;
                //     results.add(result);
                //     //结果输出到sse
                //     sseEmitter.send(result);
                // }
                //改进：循环条件纳入 sseCompleted，且每次 send 前检查是否已完成，已完成则跳出
                for(int i = 0;i < maxSteps && this.state != AgentState.FINISHED && !sseCompleted.get() ;i++){
                    int stepNumber = i + 1;
                    currentStep = stepNumber;
                    log.info("Executing step " + stepNumber + " of " + maxSteps);
                    //执行单步 单独实现
                    String stepResult = step();
                    String result = "Step" + stepNumber + ":" + stepResult;
                    results.add(result);
                    //emitter 已完成（客户端断开/超时）则不再 send，直接跳出
                    if(sseCompleted.get()){
                        log.warn("SSE 已完成，停止后续发送");
                        break;
                    }
                    //结果输出到sse
                    sseEmitter.send(result);
                }
                //检查是否超过限制 达到上限时循环结束 则强制得到FINISHED状态
                //其他地方也能得到FINISHED状态
                if(currentStep >= maxSteps){
                    state = AgentState.FINISHED;
                    results.add("Terminated: Reached max steps:" + maxSteps);
                    if(!sseCompleted.get()){
                        sseEmitter.send("执行结束：达到最大步骤（" + maxSteps + ")");
                    }
                }
                //正常完成：未完成时才 complete，complete 会触发 onCompletion 置标志
                if(sseCompleted.compareAndSet(false, true)){
                    sseEmitter.complete();
                }

            }
            catch(Exception e){
                state = AgentState.ERROR;
                log.error("Error executing agent", e);
                //原实现：直接 send + complete，若 emitter 已完成会再次抛异常
                // try {
                //     sseEmitter.send("执行错误" + e.getMessage());
                //     sseEmitter.complete();
                // } catch (IOException ex) {
                //     sseEmitter.completeWithError(ex);
                // }
                //改进：仅在 emitter 尚未完成时才尝试发送错误并完成
                if(sseCompleted.compareAndSet(false, true)){
                    try {
                        sseEmitter.send("执行错误" + e.getMessage());
                        sseEmitter.complete();
                    } catch (Exception ex) {
                        sseEmitter.completeWithError(ex);
                    }
                }
            }
            finally{
                //清理
                this.cleanup();

            }});
        //严谨 设置超时回调
        sseEmitter.onTimeout(()->{
            //置完成标志，让后台循环停止 send
            sseCompleted.set(true);
            this.state = AgentState.ERROR;
            this.cleanup();
            log.warn("SSE connection timeout");
        });

        //完成后调用（正常 complete、客户端断开都会触发）
        sseEmitter.onCompletion(()->{
            //置完成标志，让后台循环停止 send
            sseCompleted.set(true);
            this.state = AgentState.FINISHED;
            this.cleanup();
            log.info("SSE connection complete");
        });

        return sseEmitter;

    }



}
