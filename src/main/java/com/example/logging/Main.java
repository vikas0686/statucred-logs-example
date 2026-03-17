package com.example.logging;

import com.example.logging.structured.StructuredLoggingExample;
import com.example.logging.plain.PlainLoggingExample;

public class Main {
    public static void main(String[] args) {
        StructuredLoggingExample.run();
        PlainLoggingExample.run();

        System.out.println("\n===== DONE =====");
        System.out.println("Structured JSON logs: logs/app-structured.log");
        System.out.println("Plain text logs:      logs/app-plain.log");
        System.out.println("Kibana alerts:        http://localhost:5601/app/management/insightsAndAlerting/triggersActions/rules");
    }
}
