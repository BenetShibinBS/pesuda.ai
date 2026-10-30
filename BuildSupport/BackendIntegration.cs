using System;
using System.Threading;
using System.Threading.Tasks;
using FlowType;
public class BackendIntegration {
    public static void Main(string[] args) { Run(args).GetAwaiter().GetResult(); }
    static async Task Run(string[] args) {
        int launches = 0;
        using (var budget = new CancellationTokenSource(TimeSpan.FromSeconds(15))) {
            string ready = await BackendConnector.EnsureAsync(args[1], address => BackendConnector.Probe(address, budget.Token), () => { launches++; BackendConnector.LaunchLocal(args[0]); }, budget.Token);
            if (launches != 1 || !ready.StartsWith("http://127.0.0.1:")) throw new Exception("Cold start or localhost fallback failed.");
            string reused = await BackendConnector.EnsureAsync(ready, address => BackendConnector.Probe(address, budget.Token), () => { launches++; throw new Exception("Unexpected duplicate backend"); }, budget.Token);
            if (reused != ready || launches != 1) throw new Exception("Existing backend was not reused.");
            Console.WriteLine("Real HTTP integration passed: cold start, hidden local backend, localhost fallback and reuse without duplicate launch.");
        }
    }
}
