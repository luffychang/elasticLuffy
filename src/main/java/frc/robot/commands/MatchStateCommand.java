package frc.robot.commands;

import edu.wpi.first.networktables.BooleanPublisher;
import edu.wpi.first.networktables.NetworkTable;
import edu.wpi.first.networktables.NetworkTableInstance;
import edu.wpi.first.networktables.StringPublisher;
import edu.wpi.first.wpilibj.Timer;
import edu.wpi.first.wpilibj2.command.Command;
import java.util.Locale;
import java.util.function.BooleanSupplier;

public class MatchStateCommand extends Command {
  // 手动阶段依次是 10 秒过渡期、四个 25 秒轮次和 30 秒收尾期。
  private static final double TRANSITION_SECONDS = 10.0;
  private static final double SHIFT_SECONDS = 25.0;
  private static final double ENDGAME_START_SECONDS = TRANSITION_SECONDS + 4 * SHIFT_SECONDS;
  private static final double TELEOP_DURATION_SECONDS = ENDGAME_START_SECONDS + 30.0;

  // 阶段编号 0 表示过渡期，1 到 4 表示四个轮次，5 表示收尾期。
  private static final int ENDGAME_PHASE = 5;

  private final BooleanPublisher hubActive;
  private final StringPublisher matchTime;
  private final StringPublisher matchPhase;
  private final StringPublisher shiftTime;
  private final BooleanSupplier autoWinSupplier;
  private double teleopStartedAt;

  public MatchStateCommand(BooleanSupplier autoWinSupplier) {
    // 保存读取选择器的方法。每次计算比赛状态时都可以读取当前选项。
    this.autoWinSupplier = autoWinSupplier;

    // 在 Elastic 表里建立四个主题，仪表板从这些主题读取数据。
    NetworkTable table = NetworkTableInstance.getDefault().getTable("Elastic");
    hubActive = table.getBooleanTopic("isHubActive").publish();
    matchTime = table.getStringTopic("MatchTime").publish();
    matchPhase = table.getStringTopic("MatchPhase").publish();
    shiftTime = table.getStringTopic("ShiftTimeText").publish();
    publishDisabledState();
  }

  @Override
  public void initialize() {
    // 每次启用手动模式，都记录新的计时起点。
    teleopStartedAt = Timer.getFPGATimestamp();
    hubActive.set(true);
  }

  @Override
  public void execute() {
    // 用已过时间确定当前阶段。所有显示共用这个计时起点。
    double elapsed = Timer.getFPGATimestamp() - teleopStartedAt;
    int phase = getPhaseIndex(elapsed);

    // 本轮读取一次胜负，让 HUB 指示灯和阶段倒计时使用同一个结果。
    boolean autoWin = autoWinSupplier.getAsBoolean();
    hubActive.set(isHubActiveInPhase(phase, autoWin));

    // 总倒计时表示整个手动阶段还剩多久。
    matchTime.set(formatTime(TELEOP_DURATION_SECONDS - elapsed));

    // 阶段倒计时显示这一段剩余时间，连续激活时合并后续阶段。
    shiftTime.set(formatTime(getShiftTimeRemaining(elapsed, phase, autoWin)));

    // 把阶段编号转成 Elastic 上显示的文字。
    matchPhase.set(switch (phase) {
      case 0 -> "TRANSITION";
      case ENDGAME_PHASE -> "ENDGAME";
      default -> "SHIFT" + phase;
    });
  }

  private int getPhaseIndex(double elapsed) {
    // 前 10 秒是过渡期。之后每经过 25 秒，就进入下一个轮次。
    if (elapsed < TRANSITION_SECONDS) {
      return 0;
    }
    if (elapsed < ENDGAME_START_SECONDS) {
      return 1 + (int) ((elapsed - TRANSITION_SECONDS) / SHIFT_SECONDS);
    }
    return ENDGAME_PHASE;
  }

  private boolean isHubActiveInPhase(int phase, boolean autoWin) {
    // 过渡期和收尾期一直激活。胜负决定四个轮次从哪一边开始亮灯。
    return switch (phase) {
      case 0, ENDGAME_PHASE -> true;
      case 1, 3 -> !autoWin;
      case 2, 4 -> autoWin;
      default -> false;
    };
  }

  private double getShiftTimeRemaining(double elapsed, int phase, boolean autoWin) {
    // 默认从当前阶段算到它结束。HUB 未激活时，只显示这段的剩余时间。
    int lastPhase = phase;
    if (isHubActiveInPhase(phase, autoWin)) {
      // 只要紧接着的下一个阶段也激活，就把倒计时的终点往后推。
      while (lastPhase < ENDGAME_PHASE && isHubActiveInPhase(lastPhase + 1, autoWin)) {
        lastPhase++;
      }
    }

    // 找到最后一个纳入倒计时的阶段结束时刻，再减去已过时间。
    double endsAt = lastPhase == ENDGAME_PHASE
        ? TELEOP_DURATION_SECONDS
        : TRANSITION_SECONDS + lastPhase * SHIFT_SECONDS;
    return endsAt - elapsed;
  }

  private String formatTime(double seconds) {
    // 剩余时间至少为零秒，再格式化成两位分钟和两位秒。
    int remaining = (int) Math.ceil(Math.max(0.0, seconds));
    return String.format(Locale.ROOT, "%02d:%02d", remaining / 60, remaining % 60);
  }

  @Override
  public void end(boolean interrupted) {
    // 离开手动模式时，恢复到停用状态。
    publishDisabledState();
  }

  private void publishDisabledState() {
    // 程序启动和手动模式结束时，都发布这组停用值。
    hubActive.set(false);
    matchTime.set("00:00");
    matchPhase.set("end");
    shiftTime.set("00:00");
  }
}
