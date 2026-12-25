# ItemStockHUD (Minecraft 1.21.4, Fabric, client-side)

## Build on macOS (Terminal)
Loom 1.9 needs Gradle 8.x, and `brew install gradle` installs a newer major version, so download 8.12.1:

    brew install --cask temurin@21
    export JAVA_HOME=$(/usr/libexec/java_home -v 21)
    curl -L -o ~/gradle-8.12.1.zip https://services.gradle.org/distributions/gradle-8.12.1-bin.zip
    unzip -q ~/gradle-8.12.1.zip -d ~
    cd ~/Downloads/itemstockhud
    ~/gradle-8.12.1/bin/gradle build

Optional, to get ./gradlew afterwards: `~/gradle-8.12.1/bin/gradle wrapper`

## Install
Install Fabric Loader for 1.21.4, then copy `build/libs/itemstockhud-1.0.0.jar` (not the -sources jar)
and Fabric API 0.119.4+1.21.4 into `~/Library/Application Support/minecraft/mods`.

## Use
1. Hold an item and run `/stock set`.
2. Press K to open the terminal. Payments and sell/close only count while it is open.
3. To click the pill, gear or x, open chat first (that frees the cursor).

Commands: /stock toggle | set | reset | settings | close <IGN> | info

## Rules of the engine
- Price starts at $1.00; market cap and volume start at $0.
- No decimal = UP, any decimal = DOWN. Commas do not count as decimals.
- Entry price is the price right after your own trade.
- Paying again on the same side averages the entry. Paying the other side closes the old position first.
- DOWN PnL follows the simple formula, so it can fall below -100% of the amount paid.
- Market cap is the current value of all open positions.
- Only master toggle and sensitivity are saved between launches. The market and item are per session.

## Test before streaming
Pay formats vary by server. Have a friend send one real payment and type `sell`. If nothing happens,
copy the exact chat line from `logs/latest.log` and adjust the patterns in `market/PayParser.java`.
