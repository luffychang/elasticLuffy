// 包名对应 src/main/java 下的 frc/robot/commands 目录。
package frc.robot.commands;

import edu.wpi.first.wpilibj2.command.Command;

// 继承 Command 后，这个类就可以交给 WPILib 调度器执行。
public class PrintAutoCommand extends Command {
  @Override
  public void initialize() {
    // 命令启动时打印，使用独有的文字方便确认执行的是这个类。
    System.out.println("PrintAutoCommand ran!");
  }

  @Override
  public boolean isFinished() {
    // 打印完成即可结束。调度器检查到 true 后会结束这条命令。
    return true;
  }
}
