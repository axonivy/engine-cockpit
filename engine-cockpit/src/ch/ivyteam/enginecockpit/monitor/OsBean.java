package ch.ivyteam.enginecockpit.monitor;

import static ch.ivyteam.enginecockpit.monitor.value.ValueProvider.delta;
import static ch.ivyteam.enginecockpit.monitor.value.ValueProvider.difference;
import static ch.ivyteam.enginecockpit.monitor.value.ValueProvider.format;
import static ch.ivyteam.enginecockpit.monitor.value.ValueProvider.percentage;
import static ch.ivyteam.enginecockpit.monitor.value.ValueProvider.value;

import com.sun.management.OperatingSystemMXBean;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.util.function.DoubleSupplier;

import javax.faces.bean.ManagedBean;
import javax.faces.bean.ViewScoped;

import ch.ivyteam.enginecockpit.monitor.monitor.Monitor;
import ch.ivyteam.enginecockpit.monitor.monitor.Series;
import ch.ivyteam.enginecockpit.monitor.unit.Unit;
import ch.ivyteam.enginecockpit.monitor.value.ValueProvider;

@ManagedBean
@ViewScoped
public class OsBean {
  private final Monitor memoryMonitor = Monitor.build().name("OS Memory").icon("analytics-board-graph-line")
      .yAxisLabel("Memory").reverseColors().toMonitor();
  private final Monitor cpuMonitor = Monitor.build().name("CPU Load").icon("computer-chip").yAxisLabel("Load")
      .toMonitor();
  private final Monitor networkMonitor = Monitor.build().name("Network").icon("network-signal")
      .yAxisLabel("Send / Recv").toMonitor();
  private final Monitor ioMonitor = Monitor.build().name("IO").icon("cd").yAxisLabel("Read / Write").toMonitor();

  private final OperatingSystemMXBean osMxBean = extendedOperatingSystemMxBean();
  private long[] oldTicks;
  private double cpuLoad;

  public OsBean() {
    setupCpuMonitor();
    setupMemoryMonitor();
    setupNetworkMonitor();
    setupIoMonitor();
  }

  private void setupCpuMonitor() {
    cpuMonitor.addInfoValue(format("%.1f", cpuLoad()));
    cpuMonitor.addInfoValue(format("%d Cores", cpuCores()));
    cpuMonitor.addInfoValue(format("%d Threads", cpuThreads()));
    cpuMonitor.addSeries(Series.build(cpuLoad(), "Load").fill().smoothLine().toSeries());
  }

  private void setupMemoryMonitor() {
    memoryMonitor.addInfoValue(format("%4d of %4d (%.1f)", memoryUsed(), memoryMax(), memoryUsage()));

    boolean containerMemoryLimited = hasContainerMemoryLimit();
    if (containerMemoryLimited) {
      memoryMonitor.addInfoValue(format("Container %4d of %4d (%.1f)",
          memoryContainerUsed(), memoryContainerLimit(), memoryContainerUsage()));
    }
    memoryMonitor.addInfoValue(format("JVM Heap used %4d", memoryJvmUsed()));
    memoryMonitor.addInfoValue(format("Process resident memory %4d", memoryProcessResident()));

    memoryMonitor.addSeries(
        Series.build(memoryProcessResident(), "Process resident memory").smoothLine().toSeries());
    memoryMonitor.addSeries(Series.build(memoryJvmUsed(), "JVM Heap").fill().smoothLine().toSeries());
    if (containerMemoryLimited) {
      memoryMonitor.addSeries(
          Series.build(memoryContainerUsed(), "Container memory usage").fill().smoothLine().toSeries(), 3);
      memoryMonitor.addSeries(
          Series.build(memoryContainerLimit(), "Container memory limit").smoothLine().toSeries(), 4);
    }
    memoryMonitor.addSeries(
        Series.build(memoryUsed(), "OS Memory usage").fill().smoothLine().toSeries(), 2);
  }

  private void setupNetworkMonitor() {
    networkMonitor.addInfoValue(format("Sending %4d / %4d", networkSend(), networkSendTotal()));
    networkMonitor.addInfoValue(format("Receiving %4d / %4d", networkReceive(), networkReceiveTotal()));
    networkMonitor.addSeries(Series.build(networkSend(), "Send").smoothLine().toSeries());
    networkMonitor.addSeries(Series.build(networkReceive(), "Receive").smoothLine().toSeries());
  }

  private void setupIoMonitor() {
    ioMonitor.addInfoValue(format("Write %4d / %4d", ioWrite(), ioWriteTotal()));
    ioMonitor.addInfoValue(format("Read %4d / %4d", ioRead(), ioReadTotal()));
    ioMonitor.addSeries(Series.build(ioWrite(), "Write").smoothLine().toSeries());
    ioMonitor.addSeries(Series.build(ioRead(), "Read").smoothLine().toSeries());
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
    var hardware = SystemHardware.current();
    if (oldTicks == null) {
      oldTicks = hardware.cpuTicks();
    }
    var currentLoad = hardware.processorLoad(oldTicks);
    if (currentLoad != 0) {
      // sometimes 0, false-positive
      cpuLoad = currentLoad;
    }
    return cpuLoad;
  }

  private ValueProvider cpuCores() {
    return value(() -> SystemHardware.current().processorPhysicalCount(), Unit.ONE);
  }

  private ValueProvider cpuThreads() {
    return value(() -> SystemHardware.current().processorLogicalCount(), Unit.ONE);
  }

  private ValueProvider memoryUsed() {
    return difference(memoryMax(), memoryAvailable());
  }

  private ValueProvider memoryMax() {
    return value(() -> SystemHardware.current().memoryTotal(), Unit.BYTES);
  }

  private ValueProvider memoryAvailable() {
    return value(() -> SystemHardware.current().memoryAvailable(), Unit.BYTES);
  }

  private ValueProvider memoryUsage() {
    return ValueProvider.percentage(ValueProvider.quotient(memoryUsed(), memoryMax()));
  }

  private boolean hasContainerMemoryLimit() {
    if (osMxBean == null) {
      return false;
    }
    var containerTotal = osMxBean.getTotalMemorySize();
    var osTotal = SystemHardware.current().memoryTotal();
    return containerTotal > 0 && osTotal > 0 && containerTotal != osTotal;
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

  private ValueProvider memoryProcessResident() {
    return value(() -> SystemHardware.current().processResidentMemory(), Unit.BYTES);
  }

  private ValueProvider memoryJvmUsed() {
    return value(() -> {
      MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
      return memory.getHeapMemoryUsage().getUsed();
    }, Unit.BYTES);
  }

  private ValueProvider networkSend() {
    return delta(networkSendTotal());
  }

  private ValueProvider networkSendTotal() {
    return value(() -> SystemHardware.current().networkSendTotal(), Unit.BYTES);
  }

  private ValueProvider networkReceive() {
    return delta(networkReceiveTotal());
  }

  private ValueProvider networkReceiveTotal() {
    return value(() -> SystemHardware.current().networkReceiveTotal(), Unit.BYTES);
  }

  private ValueProvider ioWrite() {
    return delta(ioWriteTotal());
  }

  private ValueProvider ioWriteTotal() {
    return value(() -> SystemHardware.current().ioWriteTotal(), Unit.BYTES);
  }

  private ValueProvider ioRead() {
    return delta(ioReadTotal());
  }

  private ValueProvider ioReadTotal() {
    return value(() -> SystemHardware.current().ioReadTotal(), Unit.BYTES);
  }
}
