package ch.ivyteam.enginecockpit.monitor;

import static ch.ivyteam.enginecockpit.monitor.value.ValueProvider.delta;
import static ch.ivyteam.enginecockpit.monitor.value.ValueProvider.difference;
import static ch.ivyteam.enginecockpit.monitor.value.ValueProvider.format;
import static ch.ivyteam.enginecockpit.monitor.value.ValueProvider.percentage;
import static ch.ivyteam.enginecockpit.monitor.value.ValueProvider.value;
import static ch.ivyteam.ivy.environment.Ivy.cm;
import static java.lang.String.join;
import static org.apache.commons.lang3.StringUtils.SPACE;

import com.sun.management.OperatingSystemMXBean;
import java.io.Serializable;
import java.lang.management.ManagementFactory;
import java.util.function.DoubleSupplier;

import jakarta.annotation.PostConstruct;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import ch.ivyteam.enginecockpit.monitor.monitor.Monitor;
import ch.ivyteam.enginecockpit.monitor.monitor.Series;
import ch.ivyteam.enginecockpit.monitor.unit.Unit;
import ch.ivyteam.enginecockpit.monitor.value.ValueProvider;

@Named
@ViewScoped
public class OsBean implements Serializable {
  @Inject
  private SystemHardware systemHardware;

  private final Monitor memoryMonitor = Monitor.build().name("OS Memory")
      .icon("ti ti-chart-line")
      .yAxisLabel(cm().co("/monitor/Memory"))
      .reverseColors()
      .toMonitor();
  private final Monitor cpuMonitor = Monitor.build().name(cm().co("/monitor/CPULoad"))
      .icon("ti ti-cpu")
      .yAxisLabel(cm().co("/monitor/Load"))
      .toMonitor();
  private final Monitor networkMonitor = Monitor.build().name(cm().co("/monitor/Network"))
      .icon("ti ti-building-broadcast-tower")
      .yAxisLabel(cm().co("/monitor/SendRecv"))
      .toMonitor();
  private final Monitor ioMonitor = Monitor.build().name(cm().co("/monitor/IO"))
      .icon("ti ti-device-floppy")
      .yAxisLabel(cm().co("/monitor/ReadWrite"))
      .toMonitor();

  private final OperatingSystemMXBean osMxBean = extendedOperatingSystemMxBean();
  private long[] oldTicks;
  private double cpuLoad;

  @PostConstruct
  public void init() {
    setupCpuMonitor();
    setupMemoryMonitor();
    setupNetworkMonitor();
    setupIoMonitor();
  }

  private void setupCpuMonitor() {
    var cpuUsed = join(SPACE, "%d", cm().co("/monitor/Cores"));
    var threadsUsed = join(SPACE, "%d", cm().co("/common/Threads"));
    cpuMonitor.addInfoValue(format("%.1f", cpuLoad()));
    cpuMonitor.addInfoValue(format(cpuUsed, cpuCores()));
    cpuMonitor.addInfoValue(format(threadsUsed, cpuThreads()));
    cpuMonitor.addSeries(Series.build(cpuLoad(), cm().co("/monitor/Load")).fill().smoothLine().toSeries());
  }

  private void setupMemoryMonitor() {
    var memoryOf = "%4d of %4d (%.1f)";
    memoryMonitor.addInfoValue(format(memoryOf, memoryUsed(), memoryMax(), memoryUsage()));

    boolean containerMemoryLimited = hasContainerMemoryLimit();
    if (containerMemoryLimited) {
      memoryMonitor.addInfoValue(format("Container %4d of %4d (%.1f)",
          memoryContainerUsed(), memoryContainerLimit(), memoryContainerUsage()));
    }
    memoryMonitor.addInfoValue(format("Engine %4d", engineUsed()));

    memoryMonitor.addSeries(Series.build(engineUsed(), "Engine memory usage").smoothLine().toSeries());
    if (containerMemoryLimited) {
      memoryMonitor.addSeries(
          Series.build(memoryContainerUsed(), "Container memory usage").fill().smoothLine().toSeries(), 3);
    }
    memoryMonitor.addSeries(
        Series.build(memoryUsed(), "OS memory usage").fill().smoothLine().toSeries(), 2);
  }

  private void setupNetworkMonitor() {
    var sendingData = join(SPACE, cm().co("/monitor/Sending"), "%4d / %4d");
    var receivingData = join(SPACE, cm().co("/monitor/Receiving"), "%4d / %4d");
    networkMonitor.addInfoValue(format(sendingData, networkSend(), networkSendTotal()));
    networkMonitor.addInfoValue(format(receivingData, networkReceive(), networkReceiveTotal()));
    networkMonitor.addSeries(Series.build(networkSend(), cm().co("/common/Send")).smoothLine().toSeries());
    networkMonitor.addSeries(Series.build(networkReceive(), cm().co("/common/Receive")).smoothLine().toSeries());
  }

  private void setupIoMonitor() {
    var writeData = join(SPACE, cm().co("/monitor/Write"), "%4d / %4d");
    var readData = join(SPACE, cm().co("/monitor/Read"), "%4d / %4d");
    ioMonitor.addInfoValue(format(writeData, ioWrite(), ioWriteTotal()));
    ioMonitor.addInfoValue(format(readData, ioRead(), ioReadTotal()));
    ioMonitor.addSeries(Series.build(ioWrite(), cm().co("/common/Write")).smoothLine().toSeries());
    ioMonitor.addSeries(Series.build(ioRead(), cm().co("/common/Read")).smoothLine().toSeries());
  }

  public Monitor getCpuMonitor() {
    return cpuMonitor;
  }

  public Monitor getMemoryMonitor() {
    return memoryMonitor;
  }

  public Monitor getNetworkMonitor() {
    return networkMonitor;
  }

  public Monitor getIoMonitor() {
    return ioMonitor;
  }

  private ValueProvider cpuLoad() {
    return percentage(value((DoubleSupplier) this::processorLoad, Unit.PERCENTAGE));
  }

  private double processorLoad() {
    if (oldTicks == null) {
      oldTicks = systemHardware.cpuTicks();
    }
    var currentLoad = systemHardware.processorLoad(oldTicks);
    if (currentLoad != 0) {
      // sometimes 0, false-positive
      cpuLoad = currentLoad;
    }
    return cpuLoad;
  }

  private ValueProvider cpuCores() {
    return value(() -> systemHardware.processorPhysicalCount(), Unit.ONE);
  }

  private ValueProvider cpuThreads() {
    return value(() -> systemHardware.processorLogicalCount(), Unit.ONE);
  }

  private ValueProvider memoryUsed() {
    return difference(memoryMax(), memoryAvailable());
  }

  private ValueProvider memoryMax() {
    return value(() -> systemHardware.memoryTotal(), Unit.BYTES);
  }

  private ValueProvider memoryAvailable() {
    return value(() -> systemHardware.memoryAvailable(), Unit.BYTES);
  }

  private ValueProvider memoryUsage() {
    return ValueProvider.percentage(ValueProvider.quotient(memoryUsed(), memoryMax()));
  }

  private boolean hasContainerMemoryLimit() {
    if (osMxBean == null) {
      return false;
    }
    var containerTotal = osMxBean.getTotalMemorySize();
    var osTotal = systemHardware.memoryTotal();
    return containerTotal > 0 && osTotal > 0
        && osTotal - containerTotal > osTotal / 50;
  }

  private static OperatingSystemMXBean extendedOperatingSystemMxBean() {
    var osMxBean = ManagementFactory.getOperatingSystemMXBean();
    return osMxBean instanceof OperatingSystemMXBean extended ? extended : null;
  }

  private ValueProvider memoryContainerLimit() {
    return value(osMxBean::getTotalMemorySize, Unit.BYTES);
  }

  private ValueProvider memoryContainerFree() {
    return value(osMxBean::getFreeMemorySize, Unit.BYTES);
  }

  private ValueProvider memoryContainerUsed() {
    return difference(memoryContainerLimit(), memoryContainerFree());
  }

  private ValueProvider memoryContainerUsage() {
    return ValueProvider.percentage(ValueProvider.quotient(memoryContainerUsed(), memoryContainerLimit()));
  }

  private ValueProvider engineUsed() {
    return value(() -> systemHardware.processResidentMemory(), Unit.BYTES);
  }

  private ValueProvider networkSend() {
    return delta(networkSendTotal());
  }

  private ValueProvider networkSendTotal() {
    return value(() -> systemHardware.networkSendTotal(), Unit.BYTES);
  }

  private ValueProvider networkReceive() {
    return delta(networkReceiveTotal());
  }

  private ValueProvider networkReceiveTotal() {
    return value(() -> systemHardware.networkReceiveTotal(), Unit.BYTES);
  }

  private ValueProvider ioWrite() {
    return delta(ioWriteTotal());
  }

  private ValueProvider ioWriteTotal() {
    return value(() -> systemHardware.ioWriteTotal(), Unit.BYTES);
  }

  private ValueProvider ioRead() {
    return delta(ioReadTotal());
  }

  private ValueProvider ioReadTotal() {
    return value(() -> systemHardware.ioReadTotal(), Unit.BYTES);
  }
}
