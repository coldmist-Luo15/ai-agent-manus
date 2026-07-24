package com.yupi.yuaiagent.tools;


import cn.hutool.core.io.FileUtil;
import com.yupi.yuaiagent.constant.FileConstant;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

public class FileOperationTool {

    String FILE_DIR = FileConstant.FILE_SAVE_DIR + "/file";

    @Tool(description = "Read content from a file")
    public String readFile(@ToolParam(description = "name of a file to read") String fileName) {
        String filePath = FILE_DIR + "/" + fileName;
        try{
            return FileUtil.readUtf8String(filePath);
        }
        catch (Exception e) {
            return "Error reading file " + e.getMessage();
        }
    }


    @Tool(description = "Write content to a file")
    public String writeFile(@ToolParam(description = "name of a file to write") String fileName,
                            @ToolParam(description = "content to write to the file") String content) {
        String filePath = FILE_DIR + "/" + fileName;
        try {
            FileUtil.mkdir(FILE_DIR);
            FileUtil.writeUtf8String(content, filePath);
            return "file written successfully to" + filePath;
        }
        catch (Exception e) {
            return "Error writing to file " + e.getMessage();
        }


    }


}
