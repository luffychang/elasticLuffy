// Copyright (c) FIRST and other WPILib contributors.
// Open Source Software; you can modify and/or share it under the terms of
// the WPILib BSD license file in the root directory of this project.

package frc.robot;

import edu.wpi.first.wpilibj.DriverStation;
import edu.wpi.first.wpilibj.DriverStation.Alliance;
import edu.wpi.first.wpilibj.smartdashboard.SendableChooser;
import edu.wpi.first.wpilibj.smartdashboard.SmartDashboard;
import edu.wpi.first.wpilibj2.command.Command;
import edu.wpi.first.wpilibj2.command.button.Trigger;
import frc.robot.commands.MatchStateCommand;
import frc.robot.commands.PrintAutoCommand;

public class RobotContainer {
  // 下拉菜单可以读取 FMS，也可以手动指定自动阶段的胜负。
  private final SendableChooser<String> autoWinModeChooser = new SendableChooser<>();

  public RobotContainer() {
    // 默认读取比赛数据，两个手动选项方便桌面调试。
    autoWinModeChooser.setDefaultOption("Auto (FMS)", "AUTO");
    autoWinModeChooser.addOption("Force Win", "WIN");
    autoWinModeChooser.addOption("Force Lose", "LOSE");

    // 发布到 /SmartDashboard/AutoWin Mode，Elastic 可把它显示成下拉卡片。
    SmartDashboard.putData("AutoWin Mode", autoWinModeChooser);

    configureBindings();
  }

  private void configureBindings() {
    // 启用手动模式时，比赛状态命令可以通过 isAutoWin() 读取当前选择。
    new Trigger(DriverStation::isTeleopEnabled)
        .whileTrue(new MatchStateCommand(this::isAutoWin));
  }

  private boolean isAutoWin() {
    // 手动指定胜负时，直接采用选择结果。
    String mode = autoWinModeChooser.getSelected();
    if ("WIN".equals(mode)) {
      return true;
    }
    if ("LOSE".equals(mode)) {
      return false;
    }

    // 比赛数据中的 R 或 B，表示哪个联盟的 HUB 在 SHIFT1 先停用。
    String gameData = DriverStation.getGameSpecificMessage();
    var alliance = DriverStation.getAlliance();

    // 没有联盟或有效字母时，练习先按 SHIFT1 保持激活处理。
    if (alliance.isEmpty()) {
      return false;
    }

    // 字母和我方联盟匹配时，返回 true，让我方 HUB 在 SHIFT1 停用。
    return switch (gameData) {
      case "R" -> alliance.get() == Alliance.Red;
      case "B" -> alliance.get() == Alliance.Blue;
      default -> false;
    };
  }

  public Command getAutonomousCommand() {
    // 进入自动模式时，仍可用这条命令验证程序调度。
    return new PrintAutoCommand();
  }
}
