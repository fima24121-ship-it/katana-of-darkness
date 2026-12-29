local Players = game:GetService("Players")
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local player = Players.LocalPlayer
local remotes = ReplicatedStorage:WaitForChild("GWR_Remotes")
local StateUpdate = remotes:WaitForChild("StateUpdate")
local Toast = remotes:WaitForChild("Toast")
local BuySeeds = remotes:WaitForChild("BuySeeds")

local gui = Instance.new("ScreenGui")
gui.Name = "GWR_HUD"
gui.ResetOnSpawn = false
gui.Parent = player:WaitForChild("PlayerGui")

local function makeLabel(name, text, size, position, color)
    local label = Instance.new("TextLabel")
    label.Name = name
    label.Size = size
    label.Position = position
    label.BackgroundColor3 = Color3.fromRGB(35, 45, 75)
    label.BackgroundTransparency = 0.08
    label.Text = text
    label.TextColor3 = color or Color3.new(1, 1, 1)
    label.TextScaled = true
    label.Font = Enum.Font.GothamBold
    label.Parent = gui
    local corner = Instance.new("UICorner")
    corner.CornerRadius = UDim.new(0, 14)
    corner.Parent = label
    return label
end

local stats = makeLabel("Stats", "🌱  GROW WITH RAIN", UDim2.fromOffset(300, 58), UDim2.fromOffset(20, 20), Color3.fromRGB(180, 255, 190))
stats.TextXAlignment = Enum.TextXAlignment.Left
stats.Text = "  🌱 GROW WITH RAIN  |  Loading..."
local weather = makeLabel("Weather", "☀️ SUNNY", UDim2.fromOffset(210, 46), UDim2.fromOffset(20, 88), Color3.fromRGB(255, 225, 130))

local buy = Instance.new("TextButton")
buy.Name = "BuySeeds"
buy.Size = UDim2.fromOffset(210, 52)
buy.Position = UDim2.fromOffset(20, 144)
buy.BackgroundColor3 = Color3.fromRGB(255, 175, 65)
buy.TextColor3 = Color3.fromRGB(55, 45, 65)
buy.Text = "BUY 3 SEEDS  ·  25 COINS"
buy.TextScaled = true
buy.Font = Enum.Font.GothamBlack
buy.Parent = gui
local corner = Instance.new("UICorner")
corner.CornerRadius = UDim.new(0, 14)
corner.Parent = buy

local toast = makeLabel("Toast", "", UDim2.fromOffset(430, 48), UDim2.new(0.5, -215, 0, 24), Color3.fromRGB(255, 255, 255))
toast.Visible = false
toast.BackgroundColor3 = Color3.fromRGB(50, 65, 95)

local weatherEmoji = {
    Sunny = "☀️",
    Rain = "🌧️",
    ["Golden Rain"] = "🌟",
    ["Rainbow Shower"] = "🌈",
}

StateUpdate.OnClientEvent:Connect(function(coins, seeds, weatherName)
    stats.Text = string.format("  🌱 GROW WITH RAIN   |   %d coins   |   %d seeds", coins, seeds)
    weather.Text = (weatherEmoji[weatherName] or "🌦️") .. "  " .. string.upper(weatherName or "SUNNY")
end)

Toast.OnClientEvent:Connect(function(message)
    toast.Text = tostring(message)
    toast.Visible = true
    task.delay(3, function()
        toast.Visible = false
    end)
end)

buy.MouseButton1Click:Connect(function()
    BuySeeds:FireServer()
end)
